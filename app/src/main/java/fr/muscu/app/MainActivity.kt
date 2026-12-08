package fr.muscu.app

import android.os.Bundle
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.lifecycle.lifecycleScope
import fr.muscu.app.data.MuscuRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import fr.muscu.app.ui.exercises.ExerciseEditScreen
import fr.muscu.app.ui.exercises.ExercisesScreen
import fr.muscu.app.ui.measurements.MeasurementsScreen
import fr.muscu.app.ui.theme.MuscuColors
import fr.muscu.app.ui.theme.MuscuTheme
import fr.muscu.app.ui.week.WeekScreen

private object Routes {
    const val WEEK = "week"
    const val EXERCISES = "exercises"
    const val MEASUREMENTS = "measurements"
    const val EXERCISE_EDIT = "exercise/{id}"
    fun exercise(id: Long = -1) = "exercise/$id"
}

class MainActivity : ComponentActivity() {
    private var backupExportInProgress = false
    private var preparedBackup: MuscuRepository.BackupExport? = null

    private val exportBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        val backup = preparedBackup
        preparedBackup = null
        if (uri != null && backup != null) lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(backup.json) }
                        ?: throw IOException("Impossible d’écrire le fichier de sauvegarde")
                }
                val total = backup.exerciseCount + backup.entryCount + backup.measurementCount
                val summary = if (total == 0) {
                    "Fichier créé, mais aucune donnée trouvée dans cette installation."
                } else {
                    "Export créé : ${backup.exerciseCount} exercices, ${backup.entryCount} séances, ${backup.measurementCount} mensurations."
                }
                val imageWarning = if (backup.missingImages.isEmpty()) "" else
                    " ${backup.missingImages.size} image(s) n’ont pas pu être lues."
                android.widget.Toast.makeText(this@MainActivity, summary + imageWarning, android.widget.Toast.LENGTH_LONG).show()
            } catch (error: Exception) {
                android.widget.Toast.makeText(this@MainActivity, "Export impossible : ${error.message}", android.widget.Toast.LENGTH_LONG).show()
            } finally {
                backupExportInProgress = false
            }
        } else backupExportInProgress = false
    }

    private fun startBackupExport() {
        if (backupExportInProgress) return
        backupExportInProgress = true
        lifecycleScope.launch {
            try {
                val backup = (application as MuscuApp).repository.exportBackup()
                if (backup.exerciseCount + backup.entryCount + backup.measurementCount == 0) {
                    backupExportInProgress = false
                    android.widget.Toast.makeText(
                        this@MainActivity,
                        "Aucune donnée trouvée dans cette installation. Aucun fichier vide n’a été créé.",
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                    return@launch
                }
                preparedBackup = backup
                exportBackup.launch("muscu-sauvegarde.json")
            } catch (error: Exception) {
                preparedBackup = null
                backupExportInProgress = false
                android.widget.Toast.makeText(this@MainActivity, "Préparation de l’export impossible : ${error.message}", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MuscuTheme {
                val nav = rememberNavController()
                val backStack by nav.currentBackStackEntryAsState()
                val route = backStack?.destination?.route

                Scaffold(
                    containerColor = MuscuColors.Background,
                    bottomBar = {
                        if (route == Routes.WEEK || route == Routes.EXERCISES || route == Routes.MEASUREMENTS) {
                            NavigationBar(containerColor = MuscuColors.Surface) {
                                listOf(
                                    Triple(Routes.WEEK, "Semaine", Icons.Outlined.CalendarMonth),
                                    Triple(Routes.EXERCISES, "Exercices", Icons.AutoMirrored.Outlined.FormatListBulleted),
                                    Triple(Routes.MEASUREMENTS, "Mesures", Icons.Outlined.Straighten),
                                ).forEach { (dest, label, icon) ->
                                    NavigationBarItem(
                                        selected = route == dest,
                                        onClick = {
                                            nav.navigate(dest) {
                                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = { Icon(icon, null) },
                                        label = { Text(label) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MuscuColors.Primary,
                                            selectedTextColor = MuscuColors.Primary,
                                            indicatorColor = MuscuColors.PrimaryLight,
                                            unselectedIconColor = MuscuColors.TextSecondary,
                                            unselectedTextColor = MuscuColors.TextSecondary,
                                        ),
                                    )
                                }
                            }
                        }
                    },
                ) { padding ->
                    NavHost(nav, startDestination = Routes.WEEK, modifier = Modifier.padding(padding)) {
                        composable(Routes.WEEK) {
                            WeekScreen(onCreateExercise = { nav.navigate(Routes.exercise()) }, onExportBackup = ::startBackupExport)
                        }
                        composable(Routes.EXERCISES) {
                            ExercisesScreen(
                                onOpenExercise = { nav.navigate(Routes.exercise(it)) },
                                onNewExercise = { nav.navigate(Routes.exercise()) },
                            )
                        }
                        composable(Routes.MEASUREMENTS) {
                            MeasurementsScreen()
                        }
                        composable(
                            Routes.EXERCISE_EDIT,
                            arguments = listOf(navArgument("id") { type = NavType.LongType }),
                        ) { entry ->
                            ExerciseEditScreen(
                                exerciseId = entry.arguments?.getLong("id") ?: -1,
                                onBack = {
                                    // Évite un double retour (ex. sauvegarde asynchrone + appui retour).
                                    if (nav.currentBackStackEntry?.id == entry.id) nav.popBackStack()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
