package com.vexel.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vexel.studio.ui.about.AboutScreen
import com.vexel.studio.ui.editor.EditorScreen
import com.vexel.studio.ui.editor.EditorViewModel
import com.vexel.studio.ui.home.HomeScreen
import com.vexel.studio.ui.home.HomeViewModel
import com.vexel.studio.ui.theme.VexelTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#0D0D0F")),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#0D0D0F"))
        )

        val app = application as VexelApplication

        setContent {
            VexelTheme {
                val navController = rememberNavController()
                NavHost(navController = navController, startDestination = "home") {
                    composable("home") {
                        val homeViewModel: HomeViewModel = viewModel(
                            factory = HomeViewModel.Factory(app.projectRepository)
                        )
                        HomeScreen(
                            viewModel = homeViewModel,
                            onOpenProject = { projectId ->
                                navController.navigate("editor/$projectId")
                            },
                            onOpenAbout = {
                                navController.navigate("about")
                            }
                        )
                    }
                    composable(
                        route = "editor/{projectId}",
                        arguments = listOf(navArgument("projectId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val projectId = backStackEntry.arguments?.getString("projectId") ?: return@composable
                        val editorViewModel: EditorViewModel = viewModel(
                            factory = EditorViewModel.Factory(
                                projectId = projectId,
                                repository = app.projectRepository,
                                metadataHelper = app.mediaMetadataHelper,
                                audioAnalyzer = app.audioAnalyzer,
                                videoExporter = app.videoExporter
                            )
                        )
                        EditorScreen(
                            viewModel = editorViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("about") {
                        AboutScreen(
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
