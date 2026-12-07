package com.example.data.backup

import android.content.Context
import android.net.Uri
import com.example.data.local.FocusFlowDatabase
import com.example.data.local.entity.AppRuleEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.GoalProgressEntity
import com.example.data.local.entity.ScheduleEntity
import com.example.data.local.entity.WebsiteRuleEntity
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.preferences.UserPreferencesState
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class LocalBackupManager(
    private val context: Context,
    private val database: FocusFlowDatabase,
    private val prefsRepo: UserPreferencesRepository
) {
    suspend fun exportToUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val json = buildBackupJson()
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(json.toString(2).toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Unable to open destination file for writing.")
            json.optJSONArray("appRules")?.length() ?: 0
        }
    }

    suspend fun importFromUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Unable to read backup file.")
            applyBackupJson(JSONObject(raw))
        }
    }

    suspend fun buildBackupJson(): JSONObject {
        val prefs = prefsRepo.getSnapshot()
        val appRules = database.appRuleDao().getAllRulesOnce()
        val schedules = database.scheduleDao().getAllSchedulesOnce()
        val sessions = database.focusSessionDao().getAllSessionsOnce()
        val websites = database.websiteRuleDao().getAllWebsiteRulesOnce()
        val goals = database.goalProgressDao().getAllGoalsOnce()

        return JSONObject().apply {
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            put("preferences", JSONObject().apply {
                put("themeMode", prefs.themeMode.name)
                put("dailyScreenGoalMinutes", prefs.dailyScreenGoalMinutes)
                put("dailyFocusGoalMinutes", prefs.dailyFocusGoalMinutes)
                put("dailyStudyGoalMinutes", prefs.dailyStudyGoalMinutes)
                put("defaultFocusMinutes", prefs.defaultFocusMinutes)
                put("defaultBreakMinutes", prefs.defaultBreakMinutes)
                put("strictModeEnabled", prefs.strictModeEnabled)
                put("strictModeCooldownSeconds", prefs.strictModeCooldownSeconds)
                put("productiveModeEnabled", prefs.productiveModeEnabled)
                put("websiteBlockerEnabled", prefs.websiteBlockerEnabled)
                put("notificationBatchingEnabled", prefs.notificationBatchingEnabled)
                put("hapticsEnabled", prefs.hapticsEnabled)
                put("focusPoints", prefs.focusPoints)
                put("currentStreak", prefs.currentStreak)
                put("longestStreak", prefs.longestStreak)
                put("lastActiveDateKey", prefs.lastActiveDateKey)
            })
            put("appRules", JSONArray().apply {
                appRules.forEach { r ->
                    put(JSONObject().apply {
                        put("packageName", r.packageName)
                        put("appName", r.appName)
                        put("category", r.category)
                        put("isBlocked", r.isBlocked)
                        put("blockUntilEpochMs", r.blockUntilEpochMs)
                        put("dailyLimitMinutes", r.dailyLimitMinutes)
                        put("warningThresholdPct", r.warningThresholdPct)
                        put("isAllowedInFocus", r.isAllowedInFocus)
                        put("isProductiveApp", r.isProductiveApp)
                    })
                }
            })
            put("schedules", JSONArray().apply {
                schedules.forEach { s ->
                    put(JSONObject().apply {
                        put("title", s.title)
                        put("startMinuteOfDay", s.startMinuteOfDay)
                        put("endMinuteOfDay", s.endMinuteOfDay)
                        put("daysMask", s.daysMask)
                        put("targetPackagesCsv", s.targetPackagesCsv)
                        put("isEnabled", s.isEnabled)
                        put("isStrict", s.isStrict)
                    })
                }
            })
            put("focusSessions", JSONArray().apply {
                sessions.forEach { f ->
                    put(JSONObject().apply {
                        put("mode", f.mode)
                        put("plannedMinutes", f.plannedMinutes)
                        put("completedMinutes", f.completedMinutes)
                        put("breakMinutes", f.breakMinutes)
                        put("startedAt", f.startedAt)
                        put("endedAt", f.endedAt)
                        put("status", f.status)
                        put("distractionAttempts", f.distractionAttempts)
                        put("goalLabel", f.goalLabel)
                    })
                }
            })
            put("websiteRules", JSONArray().apply {
                websites.forEach { w ->
                    put(JSONObject().apply {
                        put("domain", w.domain)
                        put("listType", w.listType)
                        put("isEnabled", w.isEnabled)
                        put("addedAt", w.addedAt)
                    })
                }
            })
            put("goalProgress", JSONArray().apply {
                goals.forEach { g ->
                    put(JSONObject().apply {
                        put("dateKey", g.dateKey)
                        put("dailyScreenGoalMinutes", g.dailyScreenGoalMinutes)
                        put("focusGoalMinutes", g.focusGoalMinutes)
                        put("focusCompletedMinutes", g.focusCompletedMinutes)
                        put("studyGoalMinutes", g.studyGoalMinutes)
                        put("studyCompletedMinutes", g.studyCompletedMinutes)
                        put("streakCount", g.streakCount)
                        put("focusPoints", g.focusPoints)
                    })
                }
            })
        }
    }

    suspend fun applyBackupJson(root: JSONObject): Int {
        var restoredCount = 0
        root.optJSONObject("preferences")?.let { p ->
            val current = prefsRepo.getSnapshot()
            val mode = runCatching { ThemeMode.valueOf(p.optString("themeMode", current.themeMode.name)) }
                .getOrDefault(current.themeMode)
            prefsRepo.restoreFromBackup(
                current.copy(
                    themeMode = mode,
                    dailyScreenGoalMinutes = p.optInt("dailyScreenGoalMinutes", current.dailyScreenGoalMinutes),
                    dailyFocusGoalMinutes = p.optInt("dailyFocusGoalMinutes", current.dailyFocusGoalMinutes),
                    dailyStudyGoalMinutes = p.optInt("dailyStudyGoalMinutes", current.dailyStudyGoalMinutes),
                    defaultFocusMinutes = p.optInt("defaultFocusMinutes", current.defaultFocusMinutes),
                    defaultBreakMinutes = p.optInt("defaultBreakMinutes", current.defaultBreakMinutes),
                    strictModeEnabled = p.optBoolean("strictModeEnabled", current.strictModeEnabled),
                    strictModeCooldownSeconds = p.optInt("strictModeCooldownSeconds", current.strictModeCooldownSeconds),
                    productiveModeEnabled = p.optBoolean("productiveModeEnabled", current.productiveModeEnabled),
                    websiteBlockerEnabled = p.optBoolean("websiteBlockerEnabled", current.websiteBlockerEnabled),
                    notificationBatchingEnabled = p.optBoolean("notificationBatchingEnabled", current.notificationBatchingEnabled),
                    hapticsEnabled = p.optBoolean("hapticsEnabled", current.hapticsEnabled),
                    focusPoints = p.optInt("focusPoints", current.focusPoints),
                    currentStreak = p.optInt("currentStreak", current.currentStreak),
                    longestStreak = p.optInt("longestStreak", current.longestStreak),
                    lastActiveDateKey = p.optString("lastActiveDateKey", current.lastActiveDateKey)
                )
            )
        }

        root.optJSONArray("appRules")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        AppRuleEntity(
                            packageName = o.getString("packageName"),
                            appName = o.optString("appName", o.getString("packageName")),
                            category = o.optString("category", "OTHER"),
                            isBlocked = o.optBoolean("isBlocked", false),
                            blockUntilEpochMs = o.optLong("blockUntilEpochMs", 0L),
                            dailyLimitMinutes = o.optInt("dailyLimitMinutes", 0),
                            warningThresholdPct = o.optInt("warningThresholdPct", 80),
                            isAllowedInFocus = o.optBoolean("isAllowedInFocus", false),
                            isProductiveApp = o.optBoolean("isProductiveApp", false)
                        )
                    )
                }
            }
            if (list.isNotEmpty()) {
                database.appRuleDao().upsertRules(list)
                restoredCount += list.size
            }
        }

        root.optJSONArray("schedules")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ScheduleEntity(
                            title = o.getString("title"),
                            startMinuteOfDay = o.getInt("startMinuteOfDay"),
                            endMinuteOfDay = o.getInt("endMinuteOfDay"),
                            daysMask = o.getInt("daysMask"),
                            targetPackagesCsv = o.optString("targetPackagesCsv", ""),
                            isEnabled = o.optBoolean("isEnabled", true),
                            isStrict = o.optBoolean("isStrict", false)
                        )
                    )
                }
            }
            if (list.isNotEmpty()) {
                database.scheduleDao().clearAll()
                database.scheduleDao().upsertSchedules(list)
                restoredCount += list.size
            }
        }

        root.optJSONArray("focusSessions")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        FocusSessionEntity(
                            mode = o.getString("mode"),
                            plannedMinutes = o.getInt("plannedMinutes"),
                            completedMinutes = o.getInt("completedMinutes"),
                            breakMinutes = o.getInt("breakMinutes"),
                            startedAt = o.getLong("startedAt"),
                            endedAt = o.getLong("endedAt"),
                            status = o.getString("status"),
                            distractionAttempts = o.optInt("distractionAttempts", 0),
                            goalLabel = o.optString("goalLabel", "Deep Focus")
                        )
                    )
                }
            }
            if (list.isNotEmpty()) {
                database.focusSessionDao().clearAll()
                database.focusSessionDao().insertSessions(list)
                restoredCount += list.size
            }
        }

        root.optJSONArray("websiteRules")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        WebsiteRuleEntity(
                            domain = o.getString("domain"),
                            listType = o.optString("listType", "BLOCK"),
                            isEnabled = o.optBoolean("isEnabled", true),
                            addedAt = o.optLong("addedAt", System.currentTimeMillis())
                        )
                    )
                }
            }
            if (list.isNotEmpty()) {
                database.websiteRuleDao().upsertRules(list)
                restoredCount += list.size
            }
        }

        root.optJSONArray("goalProgress")?.let { arr ->
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        GoalProgressEntity(
                            dateKey = o.getString("dateKey"),
                            dailyScreenGoalMinutes = o.optInt("dailyScreenGoalMinutes", 180),
                            focusGoalMinutes = o.optInt("focusGoalMinutes", 60),
                            focusCompletedMinutes = o.optInt("focusCompletedMinutes", 0),
                            studyGoalMinutes = o.optInt("studyGoalMinutes", 90),
                            studyCompletedMinutes = o.optInt("studyCompletedMinutes", 0),
                            streakCount = o.optInt("streakCount", 0),
                            focusPoints = o.optInt("focusPoints", 0)
                        )
                    )
                }
            }
            if (list.isNotEmpty()) {
                database.goalProgressDao().upsertGoals(list)
            }
        }

        return restoredCount
    }
}
