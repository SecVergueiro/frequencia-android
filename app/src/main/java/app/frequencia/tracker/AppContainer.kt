package app.frequencia.tracker

import android.app.Application
import android.content.Context
import app.frequencia.tracker.data.db.AcademicDatabase
import app.frequencia.tracker.data.preferences.AppPreferencesRepository
import app.frequencia.tracker.data.repository.AcademicRepository
import app.frequencia.tracker.notifications.ReminderNotifier
import app.frequencia.tracker.notifications.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Grafo de dependências do aplicativo, construído à mão.
 *
 * São dois objetos. Um framework de injeção adicionaria geração de código e tempo de build sem
 * remover nenhuma complexidade real deste tamanho.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database: AcademicDatabase by lazy { AcademicDatabase.build(appContext) }
    val academicRepository: AcademicRepository by lazy { AcademicRepository(database) }
    val preferencesRepository: AppPreferencesRepository by lazy {
        AppPreferencesRepository(appContext)
    }
}

class FrequenciaApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        ReminderNotifier.ensureChannel(this)
        // KEEP, não REPLACE: se já existe um lembrete pendente para hoje, reabrir o aplicativo não
        // pode empurrá-lo para amanhã. Uma mudança explícita de horário em Ajustes é quem usa REPLACE.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            val primary = container.preferencesRepository.primaryReminderTime.first()
            val secondary = container.preferencesRepository.secondaryReminderTime.first()
            ReminderScheduler.scheduleDaily(this@FrequenciaApplication, primary, secondary, replace = false)
        }
    }
}
