package com.zhangtian1e.bluegenelocal

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.zhangtian1e.bluegenelocal.data.local.AppDatabase
import com.zhangtian1e.bluegenelocal.data.local.SettingsStore
import com.zhangtian1e.bluegenelocal.data.repo.BankRepository
import com.zhangtian1e.bluegenelocal.data.sample.SampleImporter
import com.zhangtian1e.bluegenelocal.ui.banks.BankDetailScreen
import com.zhangtian1e.bluegenelocal.ui.home.HomeScreen
import com.zhangtian1e.bluegenelocal.ui.quiz.QuizScreen
import com.zhangtian1e.bluegenelocal.ui.quiz.QuizViewModel
import com.zhangtian1e.bluegenelocal.ui.theme.BlueGeneLocalTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val repo = remember { BankRepository(applicationContext) }
            val settings = remember { SettingsStore(applicationContext) }
            val themeMode by settings.themeMode.collectAsStateWithLifecycle(initialValue = "system")

            LaunchedEffect(Unit) {
                SampleImporter.ensure(AppDatabase.get(applicationContext))
            }

            BlueGeneLocalTheme(themeMode = themeMode) {
                val nav = rememberNavController()
                NavHost(navController = nav, startDestination = "home") {
                    composable("home") {
                        HomeScreen(
                            repo = repo,
                            settings = settings,
                            onOpenBank = { nav.navigate("bank/$it") },
                            onQuiz = { nav.navigate(it) },
                        )
                    }
                    composable("bank/{bankKey}") { entry ->
                        BankDetailScreen(
                            repo = repo,
                            bankKey = entry.arguments?.getString("bankKey").orEmpty(),
                            onQuiz = { nav.navigate(it) },
                            onBack = { nav.popBackStack() },
                        )
                    }
                    composable("quiz/{bankKey}/{mode}/{source}/{count}/{order}/{limit}") {
                        val vm: QuizViewModel = viewModel()
                        QuizScreen(vm = vm, onExit = { nav.popBackStack() })
                    }
                }
            }
        }
    }
}
