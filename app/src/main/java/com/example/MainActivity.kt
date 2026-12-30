package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FieldCheckDatabase
import com.example.data.InspectionRepository
import com.example.data.PhotoStorageManager
import com.example.pdf.PdfReportGenerator
import com.example.ui.FieldCheckApp
import com.example.ui.state.FieldCheckViewModel
import com.example.ui.theme.FieldCheckTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            FieldCheckTheme {
                val appViewModel: FieldCheckViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val database = FieldCheckDatabase.getInstance(app)
                            val repository = InspectionRepository(database)
                            val photoStorage = PhotoStorageManager(app)
                            val pdfGenerator = PdfReportGenerator(app, photoStorage)
                            FieldCheckViewModel(
                                repository = repository,
                                photoStorage = photoStorage,
                                pdfGenerator = pdfGenerator,
                            )
                        }
                    }
                )
                FieldCheckApp(viewModel = appViewModel)
            }
        }
    }
}
