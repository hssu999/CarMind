package com.hussain.carmind.data.trip

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Zero-dependency SQLite database helper for offline trip history (`trips`) and
 * 3-second telemetry samples (`trip_samples`, auto-pruned after 30 days).
 */
class CarMindDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_TRIPS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                start_time_ms INTEGER NOT NULL,
                end_time_ms INTEGER NOT NULL,
                distance_km REAL NOT NULL,
                duration_seconds INTEGER NOT NULL,
                idle_seconds INTEGER NOT NULL,
                total_fuel_liters REAL NOT NULL,
                idle_fuel_liters REAL NOT NULL,
                fuel_cost_sar REAL NOT NULL,
                avg_fuel_economy_km_l REAL NOT NULL,
                max_fuel_economy_km_l REAL NOT NULL,
                avg_speed_kmh REAL NOT NULL,
                max_speed_kmh INTEGER NOT NULL,
                avg_rpm INTEGER NOT NULL,
                max_rpm INTEGER NOT NULL,
                avg_coolant_c REAL NOT NULL,
                max_coolant_c INTEGER NOT NULL,
                avg_iat_c REAL NOT NULL,
                max_iat_c INTEGER NOT NULL,
                avg_maf_gs REAL NOT NULL,
                max_maf_gs REAL NOT NULL,
                avg_engine_load REAL NOT NULL,
                max_engine_load REAL NOT NULL,
                avg_stft REAL NOT NULL,
                avg_ltft REAL NOT NULL,
                harsh_accel_count INTEGER NOT NULL,
                harsh_brake_count INTEGER NOT NULL,
                overspeed_count INTEGER NOT NULL,
                overspeed_seconds INTEGER NOT NULL,
                high_rpm_seconds INTEGER NOT NULL,
                co2_kg REAL NOT NULL,
                safe_score INTEGER NOT NULL,
                eco_score INTEGER NOT NULL,
                health_status TEXT NOT NULL,
                health_reasons_json TEXT NOT NULL,
                ai_summary_json TEXT NOT NULL,
                ai_analyzed INTEGER NOT NULL DEFAULT 0,
                is_simulated INTEGER NOT NULL DEFAULT 0,
                vehicle_id INTEGER NOT NULL DEFAULT 1,
                vehicle_name TEXT NOT NULL DEFAULT '',
                dtc_codes_json TEXT NOT NULL DEFAULT '[]'
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_TRIP_SAMPLES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                trip_id INTEGER NOT NULL,
                timestamp_ms INTEGER NOT NULL,
                speed_kmh INTEGER NOT NULL,
                rpm INTEGER NOT NULL,
                coolant_c INTEGER NOT NULL,
                stft REAL NOT NULL,
                ltft REAL NOT NULL,
                maf_gs REAL NOT NULL,
                engine_load REAL NOT NULL,
                fuel_economy_km_l REAL NOT NULL,
                battery_voltage REAL NOT NULL DEFAULT 0.0,
                intake_air_temp_c INTEGER NOT NULL DEFAULT 0,
                throttle_pos REAL NOT NULL DEFAULT 0.0,
                transmission_temp_c REAL,
                FOREIGN KEY(trip_id) REFERENCES $TABLE_TRIPS(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )

        db.execSQL("CREATE INDEX idx_trips_start_time ON $TABLE_TRIPS(start_time_ms DESC)")
        db.execSQL("CREATE INDEX idx_samples_trip_ts ON $TABLE_TRIP_SAMPLES(trip_id, timestamp_ms ASC)")
        db.execSQL("CREATE INDEX idx_samples_ts ON $TABLE_TRIP_SAMPLES(timestamp_ms)")

        createPhase4AiTables(db)
        createPhase5VehicleAndMaintenanceTables(db)
        createPhase55TripRouteTables(db)
        upgradeToV6(db)
        upgradeToV7(db)
        upgradeToV8(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Safe non-destructive schema migration preserving all historical trips, samples, and AI data.
        if (oldVersion < 2) {
            createPhase4AiTables(db)
        }
        if (oldVersion < 3) {
            upgradeToV3(db)
        }
        if (oldVersion < 4) {
            createPhase55TripRouteTables(db)
        }
        if (oldVersion < 5) {
            ensureColumnExists(db, TABLE_VEHICLES, "vin", "TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 6) {
            upgradeToV6(db)
        }
        if (oldVersion < 7) {
            upgradeToV7(db)
        }
        if (oldVersion < 8) {
            upgradeToV8(db)
        }
    }

    private fun createPhase4AiTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_AI_REPORTS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL DEFAULT 1,
                type TEXT NOT NULL,
                trip_id INTEGER,
                title TEXT NOT NULL,
                severity TEXT NOT NULL,
                report_text TEXT NOT NULL,
                model_used TEXT NOT NULL,
                created_at_ms INTEGER NOT NULL,
                status TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_EMERGENCY_CAPTURES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL DEFAULT 1,
                captured_at_ms INTEGER NOT NULL,
                audio_file_path TEXT,
                user_note TEXT NOT NULL DEFAULT '',
                telemetry_snapshot_json TEXT NOT NULL,
                dtc_codes_json TEXT NOT NULL DEFAULT '[]',
                status TEXT NOT NULL,
                report_id INTEGER
            )
            """.trimIndent()
        )

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_ai_reports_created ON $TABLE_AI_REPORTS(created_at_ms DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_ai_reports_trip ON $TABLE_AI_REPORTS(trip_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_emergency_status ON $TABLE_EMERGENCY_CAPTURES(status, captured_at_ms DESC)")
    }

    private fun upgradeToV3(db: SQLiteDatabase) {
        ensureColumnExists(db, TABLE_TRIPS, "vehicle_id", "INTEGER NOT NULL DEFAULT 1")
        ensureColumnExists(db, TABLE_AI_REPORTS, "vehicle_id", "INTEGER NOT NULL DEFAULT 1")
        ensureColumnExists(db, TABLE_EMERGENCY_CAPTURES, "vehicle_id", "INTEGER NOT NULL DEFAULT 1")
        createPhase5VehicleAndMaintenanceTables(db)
    }

    private fun ensureColumnExists(
        db: SQLiteDatabase,
        table: String,
        column: String,
        definition: String
    ) {
        val exists = db.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            var found = false
            while (cursor.moveToNext()) {
                if (nameIdx >= 0 && cursor.getString(nameIdx) == column) {
                    found = true
                    break
                }
            }
            found
        }
        if (!exists) {
            db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
        }
    }

    private fun createPhase5VehicleAndMaintenanceTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_VEHICLES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                model_year TEXT NOT NULL DEFAULT '',
                engine_displacement_l REAL NOT NULL DEFAULT 2.0,
                fuel_price_per_liter REAL NOT NULL DEFAULT 2.33,
                coolant_danger_temp_c INTEGER NOT NULL DEFAULT 105,
                battery_danger_voltage REAL NOT NULL DEFAULT 11.8,
                odometer_km REAL NOT NULL DEFAULT 0.0,
                obd_mac_address TEXT NOT NULL DEFAULT '',
                vin TEXT NOT NULL DEFAULT '',
                is_active INTEGER NOT NULL DEFAULT 0,
                created_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_MAINTENANCE_REMINDERS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL DEFAULT 1,
                title TEXT NOT NULL,
                category TEXT NOT NULL,
                interval_km INTEGER NOT NULL DEFAULT 0,
                interval_months INTEGER NOT NULL DEFAULT 0,
                last_done_odometer_km REAL NOT NULL DEFAULT 0.0,
                last_done_at_ms INTEGER NOT NULL DEFAULT 0,
                notes TEXT NOT NULL DEFAULT '',
                created_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_maintenance_reminders_vehicle ON $TABLE_MAINTENANCE_REMINDERS(vehicle_id)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_MAINTENANCE_LOGS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL DEFAULT 1,
                reminder_id INTEGER,
                category TEXT NOT NULL,
                title TEXT NOT NULL,
                cost_sar REAL NOT NULL DEFAULT 0.0,
                done_at_ms INTEGER NOT NULL,
                odometer_km REAL NOT NULL DEFAULT 0.0,
                shop_name TEXT NOT NULL DEFAULT '',
                notes TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_maintenance_logs_vehicle ON $TABLE_MAINTENANCE_LOGS(vehicle_id, done_at_ms DESC)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_trips_vehicle ON $TABLE_TRIPS(vehicle_id, start_time_ms DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_ai_reports_vehicle ON $TABLE_AI_REPORTS(vehicle_id, created_at_ms DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_emergency_captures_vehicle ON $TABLE_EMERGENCY_CAPTURES(vehicle_id)")
    }

    private fun createPhase55TripRouteTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_TRIP_ROUTE_POINTS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                trip_id INTEGER NOT NULL,
                timestamp_ms INTEGER NOT NULL,
                lat REAL NOT NULL,
                lng REAL NOT NULL,
                speed_kmh INTEGER NOT NULL DEFAULT 0,
                rpm INTEGER NOT NULL DEFAULT 0,
                coolant_temp INTEGER NOT NULL DEFAULT 0,
                fuel_economy REAL NOT NULL DEFAULT 0.0,
                event_type TEXT NOT NULL DEFAULT 'NONE',
                FOREIGN KEY(trip_id) REFERENCES $TABLE_TRIPS(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_route_points_trip_ts ON $TABLE_TRIP_ROUTE_POINTS(trip_id, timestamp_ms ASC)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_route_points_ts ON $TABLE_TRIP_ROUTE_POINTS(timestamp_ms)"
        )
    }

    private fun upgradeToV6(db: SQLiteDatabase) {
        ensureColumnExists(db, TABLE_VEHICLES, "tank_capacity_l", "REAL NOT NULL DEFAULT 55.0")
        ensureColumnExists(db, TABLE_VEHICLES, "vehicle_weight_kg", "REAL NOT NULL DEFAULT 1300.0")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_AI_CHAT_SESSIONS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL,
                title TEXT NOT NULL,
                report_id INTEGER,
                context_snapshot_json TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS idx_ai_chat_sessions_vehicle_updated
            ON $TABLE_AI_CHAT_SESSIONS(vehicle_id, updated_at DESC)
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_AI_CHAT_MESSAGES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                session_id INTEGER NOT NULL,
                role TEXT NOT NULL,
                text TEXT NOT NULL,
                timestamp_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS idx_ai_chat_messages_session_ts
            ON $TABLE_AI_CHAT_MESSAGES(session_id, timestamp_ms ASC, id ASC)
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_CUSTOM_PIDS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER,
                name TEXT NOT NULL,
                unit TEXT NOT NULL DEFAULT '',
                header TEXT,
                command_hex TEXT NOT NULL,
                formula TEXT NOT NULL,
                min_val REAL NOT NULL DEFAULT 0.0,
                max_val REAL NOT NULL DEFAULT 100.0,
                enabled INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS idx_custom_pids_vehicle_enabled
            ON $TABLE_CUSTOM_PIDS(vehicle_id, enabled)
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_DYNO_RUNS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL,
                timestamp_ms INTEGER NOT NULL,
                peak_hp REAL NOT NULL,
                peak_torque_nm REAL NOT NULL,
                peak_hp_rpm INTEGER NOT NULL,
                peak_torque_rpm INTEGER NOT NULL,
                vehicle_weight_kg REAL NOT NULL,
                points_json TEXT NOT NULL,
                note TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS idx_dyno_runs_vehicle_ts
            ON $TABLE_DYNO_RUNS(vehicle_id, timestamp_ms DESC)
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_FUEL_FILLUPS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL,
                timestamp_ms INTEGER NOT NULL,
                odometer_km REAL NOT NULL DEFAULT 0.0,
                pump_liters REAL NOT NULL,
                app_estimated_liters REAL NOT NULL DEFAULT 0.0,
                cost_sar REAL NOT NULL DEFAULT 0.0,
                full_tank_flag INTEGER NOT NULL DEFAULT 1,
                suggested_factor REAL NOT NULL DEFAULT 1.0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS idx_fuel_fillups_vehicle_ts
            ON $TABLE_FUEL_FILLUPS(vehicle_id, timestamp_ms DESC)
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_GUIDED_TEST_RESULTS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL,
                test_type TEXT NOT NULL,
                timestamp_ms INTEGER NOT NULL,
                status TEXT NOT NULL,
                summary_ar TEXT NOT NULL,
                metrics_json TEXT NOT NULL DEFAULT '{}'
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS idx_guided_tests_vehicle_ts
            ON $TABLE_GUIDED_TEST_RESULTS(vehicle_id, timestamp_ms DESC)
            """.trimIndent()
        )
    }

    private fun upgradeToV7(db: SQLiteDatabase) {
        ensureColumnExists(db, TABLE_CUSTOM_PIDS, "polling_tier", "TEXT NOT NULL DEFAULT 'AUTO'")
    }

    private fun upgradeToV8(db: SQLiteDatabase) {
        ensureColumnExists(db, TABLE_TRIP_SAMPLES, "battery_voltage", "REAL NOT NULL DEFAULT 0.0")
        ensureColumnExists(db, TABLE_TRIP_SAMPLES, "intake_air_temp_c", "INTEGER NOT NULL DEFAULT 0")
        ensureColumnExists(db, TABLE_TRIP_SAMPLES, "throttle_pos", "REAL NOT NULL DEFAULT 0.0")
        ensureColumnExists(db, TABLE_TRIP_SAMPLES, "transmission_temp_c", "REAL")
    }

    companion object {
        const val DATABASE_NAME = "carmind_trips.db"
        const val DATABASE_VERSION = 8
        const val TABLE_TRIPS = "trips"
        const val TABLE_TRIP_SAMPLES = "trip_samples"
        const val TABLE_AI_REPORTS = "ai_reports"
        const val TABLE_EMERGENCY_CAPTURES = "emergency_captures"
        const val TABLE_VEHICLES = "vehicles"
        const val TABLE_MAINTENANCE_REMINDERS = "maintenance_reminders"
        const val TABLE_MAINTENANCE_LOGS = "maintenance_logs"
        const val TABLE_TRIP_ROUTE_POINTS = "trip_route_points"
        const val TABLE_AI_CHAT_SESSIONS = "ai_chat_sessions"
        const val TABLE_AI_CHAT_MESSAGES = "ai_chat_messages"
        const val TABLE_CUSTOM_PIDS = "custom_pids"
        const val TABLE_DYNO_RUNS = "dyno_runs"
        const val TABLE_FUEL_FILLUPS = "fuel_fillups"
        const val TABLE_GUIDED_TEST_RESULTS = "guided_test_results"
    }
}
