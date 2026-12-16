package com.fikriardyant.macchanger.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.fikriardyant.macchanger.core.DeviceProfileMapper
import com.fikriardyant.macchanger.core.DeviceRow
import com.fikriardyant.macchanger.core.MacAddress
import com.fikriardyant.macchanger.core.MacProfile
import com.fikriardyant.macchanger.core.MacValidationResult
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Reads/writes the desktop app's `.db` files through the Storage Access
 * Framework (user picks/creates the file, Android grants temporary access
 * to that single file — no storage permission is required or requested).
 *
 * Import reads ONLY `devices(mac, category, brand, vendor)` plus the MACs of
 * passing rows from `wifi_test_results(ok = 1)`. The `wifi_passwords` table
 * is never queried. Desktop password storage behavior is untouched.
 */
object DeviceDatabaseIO {

    private const val MAX_IMPORT_BYTES = 100L * 1024 * 1024
    private const val SQLITE_HEADER = "SQLite format 3"

    data class ReadResult(
        val rows: List<DeviceRow>,
        val passedMacs: Set<String>
    )

    fun readDevices(context: Context, uri: Uri): Result<ReadResult> {
        val tmp = File(context.cacheDir, "import_${System.currentTimeMillis()}.db")
        try {
            val total = context.contentResolver.openInputStream(uri)?.use { input ->
                var copied = 0L
                tmp.outputStream().use { output ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        copied += read
                        if (copied > MAX_IMPORT_BYTES) {
                            return@use copied
                        }
                        output.write(buffer, 0, read)
                    }
                }
                copied
            } ?: return Result.failure(IllegalArgumentException("Cannot open the selected file"))

            if (total == 0L) {
                return Result.failure(IllegalArgumentException("The selected file is empty"))
            }
            if (total > MAX_IMPORT_BYTES) {
                return Result.failure(IllegalArgumentException("The selected file is too large"))
            }
            if (!hasSqliteHeader(tmp)) {
                return Result.failure(
                    IllegalArgumentException("The selected file is not a valid SQLite database (.db)")
                )
            }
            return Result.success(readDatabaseFile(tmp))
        } catch (e: IllegalArgumentException) {
            return Result.failure(e)
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException(e.message ?: "Cannot read the selected file"))
        } finally {
            tmp.delete()
        }
    }

    private fun hasSqliteHeader(file: File): Boolean {
        val header = ByteArray(16)
        val read = file.inputStream().use { it.read(header) }
        return read == 16 && String(header, Charsets.US_ASCII).startsWith(SQLITE_HEADER)
    }

    private fun readDatabaseFile(file: File): ReadResult {
        val db = SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        try {
            if (!tableExists(db, "devices")) {
                throw IllegalArgumentException("Table 'devices' not found in the selected file")
            }
            val deviceColumns = columnNames(db, "devices")
            val required = listOf("mac", "category", "brand", "vendor")
            val missing = required.filterNot { it in deviceColumns }
            if (missing.isNotEmpty()) {
                throw IllegalArgumentException(
                    "Table 'devices' is missing columns: ${missing.joinToString(", ")}"
                )
            }

            val rows = mutableListOf<DeviceRow>()
            db.rawQuery("SELECT mac, category, brand, vendor FROM devices", null).use { cursor ->
                val macIdx = cursor.getColumnIndexOrThrow("mac")
                val catIdx = cursor.getColumnIndexOrThrow("category")
                val brandIdx = cursor.getColumnIndexOrThrow("brand")
                val vendorIdx = cursor.getColumnIndexOrThrow("vendor")
                while (cursor.moveToNext()) {
                    rows += DeviceRow(
                        mac = cursor.getString(macIdx),
                        category = cursor.getString(catIdx),
                        brand = cursor.getString(brandIdx),
                        vendor = cursor.getString(vendorIdx)
                    )
                }
            }

            val passedMacs = mutableSetOf<String>()
            if (tableExists(db, "wifi_test_results")) {
                val testColumns = columnNames(db, "wifi_test_results")
                if ("mac" in testColumns && "ok" in testColumns) {
                    db.rawQuery(
                        "SELECT mac FROM wifi_test_results WHERE CAST(ok AS INTEGER) = 1",
                        null
                    ).use { cursor ->
                        val macIdx = cursor.getColumnIndexOrThrow("mac")
                        while (cursor.moveToNext()) {
                            val raw = cursor.getString(macIdx) ?: continue
                            val valid = MacAddress.validate(raw) as? MacValidationResult.Valid
                            if (valid != null) passedMacs += valid.normalized
                        }
                    }
                }
            }
            return ReadResult(rows = rows, passedMacs = passedMacs)
        } finally {
            db.close()
        }
    }

    fun writeDevices(context: Context, uri: Uri, profiles: List<MacProfile>): Result<Int> {
        val tmp = File(context.cacheDir, "export_${System.currentTimeMillis()}.db")
        try {
            tmp.delete()
            val db = SQLiteDatabase.openOrCreateDatabase(tmp.absolutePath, null)
            try {
                db.beginTransaction()
                try {
                    db.execSQL(
                        "CREATE TABLE devices (mac TEXT, vendor TEXT, brand TEXT, category TEXT)"
                    )
                    db.execSQL(
                        "CREATE TABLE wifi_test_results (" +
                            "mac TEXT, ssid TEXT, tested_at TEXT, ok INTEGER, ip TEXT, detail TEXT)"
                    )
                    val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                    for (profile in profiles) {
                        val row = DeviceProfileMapper.exportRowFor(profile)
                        db.insert("devices", null, ContentValues().apply {
                            put("mac", row.mac)
                            put("vendor", row.vendor)
                            put("brand", row.brand)
                            put("category", row.category)
                        })
                        db.insert("wifi_test_results", null, ContentValues().apply {
                            put("mac", row.mac)
                            put("ssid", "")
                            put("tested_at", now)
                            put("ok", 1)
                            put("ip", "")
                            put("detail", "exported")
                        })
                    }
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            } finally {
                db.close()
            }

            val written = context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
                tmp.inputStream().use { input -> input.copyTo(output) }
            }
            if (written == null) {
                return Result.failure(IllegalStateException("Cannot open the destination file"))
            }
            return Result.success(profiles.size)
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException(e.message ?: "Cannot write the export file"))
        } finally {
            tmp.delete()
        }
    }

    private fun tableExists(db: SQLiteDatabase, table: String): Boolean =
        db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
            arrayOf(table)
        ).use { it.moveToFirst() }

    private fun columnNames(db: SQLiteDatabase, table: String): Set<String> {
        val names = mutableSetOf<String>()
        db.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) {
                cursor.getString(nameIdx)?.let { names += it.lowercase() }
            }
        }
        return names
    }
}
