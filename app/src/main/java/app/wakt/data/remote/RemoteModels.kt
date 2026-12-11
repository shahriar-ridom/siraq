package app.wakt.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Mirrors supabase/migrations/20261211000000_init.sql. XP and levels are computed server-side.

@Serializable
data class DailyLogUpload(
    val day: String,
    @SerialName("season_id") val seasonId: Int,
    val fajr: Int,
    val dhuhr: Int,
    val asr: Int,
    val maghrib: Int,
    val isha: Int,
    val excused: Boolean,
    /** DeedCategory.code → quantity for the day. */
    val deeds: Map<String, Int>,
)

@Serializable
data class DailyLogRemote(
    @SerialName("user_id") val userId: String,
    val day: String,
    val fajr: Int = 0,
    val level: Int = 0,
    val deeds: Map<String, Int> = emptyMap(),
)

/** This user's own day row, read back to restore history on a new install. */
@Serializable
data class OwnDailyLogRemote(
    val day: String,
    val fajr: Int = 0,
    val dhuhr: Int = 0,
    val asr: Int = 0,
    val maghrib: Int = 0,
    val isha: Int = 0,
    val excused: Boolean = false,
    val deeds: Map<String, Int> = emptyMap(),
)

@Serializable
data class ProfileRemote(
    val id: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("lifetime_xp") val lifetimeXp: Int = 0,
    @SerialName("season_id") val seasonId: Int = 0,
    @SerialName("season_xp") val seasonXp: Int = 0,
    @SerialName("strict_fard_streak") val strictFardStreak: Int = 0,
)

@Serializable
data class ProfileUpdate(
    @SerialName("display_name") val displayName: String,
    @SerialName("strict_fard_streak") val strictFardStreak: Int,
    @SerialName("active_ibadah_streak") val activeIbadahStreak: Int,
)

@Serializable
data class SquadRemote(
    val id: String,
    val name: String,
    @SerialName("invite_code") val inviteCode: String,
    @SerialName("owner_id") val ownerId: String,
    @SerialName("goal_kind") val goalKind: String,
    @SerialName("goal_target") val goalTarget: Int,
)

@Serializable
data class SquadMemberRemote(
    @SerialName("squad_id") val squadId: String,
    @SerialName("user_id") val userId: String,
)

@Serializable
data class NudgeUpload(
    @SerialName("squad_id") val squadId: String,
    @SerialName("to_user") val toUser: String,
    @SerialName("wakt_key") val waktKey: String,
)

@Serializable
data class NudgeRemote(
    val id: Long,
    @SerialName("squad_id") val squadId: String,
    @SerialName("from_user") val fromUser: String,
    @SerialName("to_user") val toUser: String,
    @SerialName("wakt_key") val waktKey: String,
    @SerialName("created_at") val createdAt: String,
)

object GoalKind {
    const val FAJR_WEEK = "fajr_week"
    const val QURAN_PAGES = "quran_pages"
}
