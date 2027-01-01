package com.samiiino.gallery.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private const val SHORTEST = 4
private const val LONGEST = 8

/** A number pad that hands over 4 to 8 digits. */
@Composable
internal fun PinPad(prompt: String, onEntered: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(prompt, style = MaterialTheme.typography.titleMedium)
        Text("\u25CF ".repeat(pin.length).ifEmpty { " " }, style = MaterialTheme.typography.headlineSmall)
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("\u232B", "0", "\u2713"))
            .forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { key ->
                        FilledTonalButton(
                            onClick = {
                                when (key) {
                                    "\u232B" -> pin = pin.dropLast(1)
                                    "\u2713" -> {
                                        val entered = pin
                                        pin = ""
                                        onEntered(entered)
                                    }
                                    else -> if (pin.length < LONGEST) pin += key
                                }
                            },
                            enabled = key != "\u2713" || pin.length >= SHORTEST,
                            modifier = Modifier.size(width = 84.dp, height = 56.dp),
                        ) { Text(key, style = MaterialTheme.typography.titleLarge) }
                    }
                }
            }
    }
}
