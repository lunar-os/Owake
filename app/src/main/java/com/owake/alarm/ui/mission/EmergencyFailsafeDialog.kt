package com.owake.alarm.ui.mission

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogActionStyle
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.Dialog
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.textfield.UnderlinedTextField
import com.itos.coui.theme.CouiTheme
import com.owake.alarm.data.MissionLogic

@Composable
fun EmergencyFailsafeDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    onSolved: () -> Unit,
) {
    var challenges by remember { mutableStateOf(MissionLogic.generateFailsafeChallenges(3)) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var answerText by remember { mutableStateOf("") }
    var wrongAttempt by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible) {
            challenges = MissionLogic.generateFailsafeChallenges(3)
            currentIndex = 0
            answerText = ""
            wrongAttempt = false
        }
    }

    val current = challenges.getOrElse(currentIndex) { challenges.first() }
    val backdrop = rememberCouiWindowBackdrop()
    val material = if (CouiDialogDefaults.isMaterialSupported() && backdrop != null) {
        CouiDialogDefaults.material(CouiTheme.isDark)
    } else null

    Dialog(
        visible = visible,
        onDismissRequest = onDismissRequest,
        title = "Emergency Failsafe (${currentIndex + 1}/${challenges.size})",
        message = "Solve all ${challenges.size} problems to turn off the alarm without your camera.",
        material = material,
        backdrop = backdrop,
        confirmAction = CouiDialogAction(
            text = "Submit",
            style = CouiDialogActionStyle.Primary,
            enabled = answerText.isNotBlank(),
            onClick = {
                val parsed = answerText.trim().toIntOrNull()
                if (parsed == current.answer) {
                    wrongAttempt = false
                    answerText = ""
                    if (currentIndex + 1 >= challenges.size) {
                        onSolved()
                    } else {
                        currentIndex++
                    }
                } else {
                    wrongAttempt = true
                }
            },
        ),
        dismissAction = CouiDialogAction(
            text = "Cancel",
            onClick = onDismissRequest,
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "${current.prompt} = ?",
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                color = CouiTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            UnderlinedTextField(
                value = answerText,
                onValueChange = {
                    answerText = it.filter { ch -> ch.isDigit() || ch == '-' }
                    wrongAttempt = false
                },
                placeholder = "Enter answer",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                autoFocus = true,
            )
            if (wrongAttempt) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Not quite — double check and try again.",
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}
