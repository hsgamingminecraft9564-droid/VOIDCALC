package com.example.customcalculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.customcalculator.feature.calculator.CalculatorScreen
import com.example.customcalculator.feature.calculator.CalculatorViewModel
import com.example.customcalculator.feature.calculator.LocalizedContent

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Surface {
                    val vm: CalculatorViewModel = viewModel()
                    val language by vm.language.collectAsState()
                    LocalizedContent(language.locale) {
                        CalculatorScreen(vm)
                    }
                }
            }
        }
    }
}
