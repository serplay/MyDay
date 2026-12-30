package com.losingsanity.serplay.domain

import androidx.annotation.StringRes
import com.losingsanity.serplay.R

data class TemplateCategory(@param:StringRes val name: Int, val color: Long)

data class Template(
    val id: String,
    @param:StringRes val name: Int,
    val emoji: String,
    val categories: List<TemplateCategory>,
)

/** Starting points for new trackers. Names are resolved in the phone's language on creation. */
object Templates {
    val all: List<Template> = listOf(
        Template("rate", R.string.tpl_rate, "⭐", listOf(
            TemplateCategory(R.string.tpl_rate_1, 0xFF7DB586),
            TemplateCategory(R.string.tpl_rate_2, 0xFFC1E8C4),
            TemplateCategory(R.string.tpl_rate_3, 0xFFFFF7A1),
            TemplateCategory(R.string.tpl_rate_4, 0xFFFFA597),
            TemplateCategory(R.string.tpl_rate_5, 0xFFFF4560),
        )),
        Template("steps", R.string.tpl_steps, "👣", listOf(
            TemplateCategory(R.string.tpl_steps_1, 0xFF7DB586),
            TemplateCategory(R.string.tpl_steps_2, 0xFFC1E8C4),
            TemplateCategory(R.string.tpl_steps_3, 0xFFB5F5EC),
            TemplateCategory(R.string.tpl_steps_4, 0xFFFFF7A1),
            TemplateCategory(R.string.tpl_steps_5, 0xFFFFC4D0),
            TemplateCategory(R.string.tpl_steps_6, 0xFFFF9BB3),
        )),
        Template("energy", R.string.tpl_energy, "⚡", listOf(
            TemplateCategory(R.string.tpl_energy_1, 0xFFFF9BE6),
            TemplateCategory(R.string.tpl_energy_2, 0xFFC1E8C4),
            TemplateCategory(R.string.tpl_energy_3, 0xFF8FD0FF),
        )),
        Template("training", R.string.tpl_training, "💪", listOf(
            TemplateCategory(R.string.tpl_training_1, 0xFFCBFFB0),
            TemplateCategory(R.string.tpl_training_2, 0xFFB9FFEC),
            TemplateCategory(R.string.tpl_training_3, 0xFFFFB8FA),
            TemplateCategory(R.string.tpl_training_4, 0xFFB8AEFF),
            TemplateCategory(R.string.tpl_training_5, 0xFFFFDCE3),
        )),
        Template("naps", R.string.tpl_naps, "💤", listOf(
            TemplateCategory(R.string.tpl_naps_1, 0xFF7DB586),
            TemplateCategory(R.string.tpl_naps_2, 0xFFC1E8C4),
            TemplateCategory(R.string.tpl_naps_3, 0xFFFFF7A1),
            TemplateCategory(R.string.tpl_naps_4, 0xFFB8AEFF),
        )),
        Template("weather", R.string.tpl_weather, "☀️", listOf(
            TemplateCategory(R.string.tpl_weather_1, 0xFFFFC45E),
            TemplateCategory(R.string.tpl_weather_2, 0xFFFFF7A1),
            TemplateCategory(R.string.tpl_weather_3, 0xFFCFD6DD),
            TemplateCategory(R.string.tpl_weather_4, 0xFF6FA8FF),
            TemplateCategory(R.string.tpl_weather_5, 0xFF7E6BD9),
            TemplateCategory(R.string.tpl_weather_6, 0xFFC9F1FF),
        )),
        Template("anxiety", R.string.tpl_anxiety, "🫣", listOf(
            TemplateCategory(R.string.tpl_anxiety_1, 0xFFFF5C8A),
            TemplateCategory(R.string.tpl_anxiety_2, 0xFFB8B4FF),
            TemplateCategory(R.string.tpl_anxiety_3, 0xFFFFB3FF),
            TemplateCategory(R.string.tpl_anxiety_4, 0xFFC1E8C4),
        )),
        Template("health", R.string.tpl_health, "🌡️", listOf(
            TemplateCategory(R.string.tpl_health_1, 0xFF7DB586),
            TemplateCategory(R.string.tpl_health_2, 0xFFFFB8CC),
            TemplateCategory(R.string.tpl_health_3, 0xFFFBDDFF),
            TemplateCategory(R.string.tpl_health_4, 0xFFFFF7A1),
            TemplateCategory(R.string.tpl_health_5, 0xFFFF8577),
            TemplateCategory(R.string.tpl_health_6, 0xFFFFBC91),
            TemplateCategory(R.string.tpl_health_7, 0xFFFF5C93),
        )),
        Template("dreams", R.string.tpl_dreams, "🌙", listOf(
            TemplateCategory(R.string.tpl_dreams_1, 0xFFFFBC91),
            TemplateCategory(R.string.tpl_dreams_2, 0xFF849BFF),
            TemplateCategory(R.string.tpl_dreams_3, 0xFFB400FF),
            TemplateCategory(R.string.tpl_dreams_4, 0xFFF0A3FF),
            TemplateCategory(R.string.tpl_dreams_5, 0xFFFF69AE),
            TemplateCategory(R.string.tpl_dreams_6, 0xFFD66BFF),
            TemplateCategory(R.string.tpl_dreams_7, 0xFF1B0A24),
        )),
        Template("period", R.string.tpl_period, "🌺", listOf(
            TemplateCategory(R.string.tpl_period_1, 0xFFFF6675),
        )),
        Template("running", R.string.tpl_running, "🏃", listOf(
            TemplateCategory(R.string.tpl_running_1, 0xFFFF7DB8),
            TemplateCategory(R.string.tpl_running_2, 0xFFFFA0FA),
            TemplateCategory(R.string.tpl_running_3, 0xFFC1E8C4),
            TemplateCategory(R.string.tpl_running_4, 0xFFC7E4FF),
            TemplateCategory(R.string.tpl_running_5, 0xFFFFCB94),
            TemplateCategory(R.string.tpl_running_6, 0xFFD0C9FF),
        )),
    )

    fun byId(id: String?): Template? = all.firstOrNull { it.id == id }
}
