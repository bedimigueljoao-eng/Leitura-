package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.CronoLivroDatabase
import com.example.data.local.ReadingPreferences
import com.example.util.TimeFormatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReadingAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = ReadingPreferences(appContext).getCurrent()
                val db = CronoLivroDatabase.getInstance(appContext)
                val dao = db.bookDao()

                val todayPages = dao.getDailyProgress(TimeFormatters.todayDateKey())?.pagesRead ?: 0
                val books = dao.observeAllBooks().first()
                val activeBook = books.firstOrNull { it.isReadingNow } ?: books.firstOrNull { !it.isCompleted }

                val body = buildString {
                    if (prefs.dailyPagesGoal > 0) {
                        val remainingToday = (prefs.dailyPagesGoal - todayPages).coerceAtLeast(0)
                        if (remainingToday == 0) {
                            append("Já cumpriu a meta de ${prefs.dailyPagesGoal} págs. hoje! ")
                        } else {
                            append("Meta de hoje: $todayPages/${prefs.dailyPagesGoal} págs. (faltam $remainingToday). ")
                        }
                    }
                    if (activeBook != null) {
                        append("Continue \"${activeBook.title}\" na página ${activeBook.displayCurrentPage}.")
                    } else {
                        append("Abra o CronoLivro para iniciar a sua leitura.")
                    }
                }

                ReadingAlarmScheduler.showReadingNotification(
                    context = appContext,
                    title = "Hora de ler — CronoLivro",
                    body = body
                )

                // Reschedule for tomorrow automatically
                if (prefs.alarmEnabled) {
                    ReadingAlarmScheduler.scheduleDailyAlarm(
                        context = appContext,
                        hour = prefs.alarmHour,
                        minute = prefs.alarmMinute
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
