package app.frequencia.tracker.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Como o aplicativo escolhe entre tema claro e escuro. */
enum class ThemeChoice {
    /** Acompanha a configuração do Android. */
    SYSTEM,
    LIGHT,
    DARK,
    ;

    companion object {
        fun fromStorage(value: String?): ThemeChoice =
            entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}

private val Context.preferencesStore: DataStore<Preferences> by preferencesDataStore("app_prefs")

/**
 * Preferências escalares do aplicativo.
 *
 * Separado do Room de propósito: uma escolha de tema não é um fato acadêmico e não pertence ao mesmo
 * banco que ocorrências e respostas. Também não participa das transações de vigência — perder a
 * preferência de tema é irrelevante, perder uma resposta não é.
 */
class AppPreferencesRepository(private val context: Context) {

    private val themeKey = stringPreferencesKey("theme_choice")
    private val primaryReminderKey = stringPreferencesKey("reminder_primary_time")
    private val secondaryReminderKey = stringPreferencesKey("reminder_secondary_time")

    val themeChoice: Flow<ThemeChoice> = context.preferencesStore.data
        .map { ThemeChoice.fromStorage(it[themeKey]) }

    suspend fun setThemeChoice(choice: ThemeChoice) {
        context.preferencesStore.edit { it[themeKey] = choice.name }
    }

    /** Lembrete principal (CONF-06). Padrão 08:00: a manhã seguinte às aulas da noite anterior. */
    val primaryReminderTime: Flow<LocalTime> = context.preferencesStore.data
        .map { it[primaryReminderKey]?.let(LocalTime::parse) ?: LocalTime.of(8, 0) }

    /** Repetição do fim do dia, para quem ainda não respondeu ao lembrete principal. */
    val secondaryReminderTime: Flow<LocalTime> = context.preferencesStore.data
        .map { it[secondaryReminderKey]?.let(LocalTime::parse) ?: LocalTime.of(20, 0) }

    suspend fun setReminderTimes(primary: LocalTime, secondary: LocalTime) {
        context.preferencesStore.edit {
            it[primaryReminderKey] = primary.toString()
            it[secondaryReminderKey] = secondary.toString()
        }
    }
}
