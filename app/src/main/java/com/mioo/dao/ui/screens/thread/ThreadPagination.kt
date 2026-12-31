package com.mioo.dao.ui.screens.thread

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mioo.dao.data.model.UiStyle
import com.mioo.dao.ui.designsystem.DaoActionButton
import com.mioo.dao.ui.designsystem.DaoAnimatedAlertDialog
import com.mioo.dao.ui.designsystem.DaoSuperDialogHost
import com.mioo.dao.ui.theme.LocalUiStyle
import com.mioo.dao.ui.theme.MiuixCardShapes

@Composable
fun PageNavigator(
    currentPage: Int,
    totalPages: Int,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onJumpClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick = onPrevPage,
            enabled = currentPage > 1
        ) {
            Text("< 上一页", style = MaterialTheme.typography.labelMedium)
        }

        OutlinedButton(
            onClick = onJumpClick,
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            modifier = Modifier.padding(horizontal = 8.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.primary
            ),
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            )
        ) {
            Text(
                text = "$currentPage / $totalPages",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }

        TextButton(
            onClick = onNextPage,
            enabled = currentPage < totalPages
        ) {
            Text("下一页 >", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun PageJumpDialog(
    currentPage: Int,
    totalPages: Int,
    onDismiss: () -> Unit,
    onJump: (Int) -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val validTarget = inputText.toIntOrNull()?.takeIf { it in 1..totalPages }

    if (LocalUiStyle.current == UiStyle.MIUIX) {
        DaoSuperDialogHost(
            title = "跳转页码",
            onDismiss = onDismiss
        ) { dismiss, dismissThen ->
            fun confirmJump() {
                val target = validTarget ?: return
                dismissThen { onJump(target) }
            }
            OutlinedTextField(
                value = inputText,
                onValueChange = { newValue ->
                    inputText = newValue.filter { it.isDigit() }
                },
                label = { Text("页码 (1 - $totalPages)") },
                shape = MiuixCardShapes.radius12,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { confirmJump() }),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DaoActionButton(
                    text = "取消",
                    onClick = dismiss,
                    modifier = Modifier.weight(1f)
                )
                DaoActionButton(
                    text = "跳转",
                    onClick = { confirmJump() },
                    primary = true,
                    enabled = validTarget != null,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    } else {
        DaoAnimatedAlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("跳转页码") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { newValue ->
                            inputText = newValue.filter { it.isDigit() }
                        },
                        label = { Text("页码 (1 - $totalPages)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = {
                            validTarget?.let { target ->
                                onDismiss()
                                onJump(target)
                            }
                        }),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = { dismiss ->
                Button(
                    onClick = { validTarget?.let { target -> dismiss { onJump(target) } } },
                    enabled = validTarget != null
                ) {
                    Text("跳转")
                }
            },
            dismissButton = { dismiss ->
                TextButton(onClick = { dismiss(null) }) {
                    Text("取消")
                }
            }
        )
    }
}
