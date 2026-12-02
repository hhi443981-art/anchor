package com.developer.anchor.ui.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.developer.anchor.data.AnchorStore
import com.developer.anchor.ui.AnchorScreen
import com.developer.anchor.ui.Muted
import com.developer.anchor.ui.PrimaryButton
import com.developer.anchor.ui.uiText

@Composable
fun OnboardingScreen(onBegin: (String) -> Unit) {
    val text = uiText()
    var goal by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val trimmed = goal.trim()
    val canBegin = trimmed.isNotEmpty() && trimmed.length <= AnchorStore.MAX_GOAL
    AnchorScreen {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(28.dp))
            AnchorMark()
            Spacer(Modifier.height(20.dp))
            Text(text.appName, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp))
            Text(
                text.tagline,
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(16.dp))
            Muted(text.onboardingBody)
            Spacer(Modifier.height(28.dp))
            OutlinedTextField(
                value = goal,
                onValueChange = { if (it.length <= AnchorStore.MAX_GOAL) goal = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text.nameTheGoal) },
                placeholder = { Text(text.goalPlaceholder) },
                supportingText = { Text(text.shownAs(trimmed)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    focus.clearFocus()
                    if (canBegin) onBegin(trimmed)
                }),
            )
            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                text = text.beginDay1,
                enabled = canBegin,
                onClick = {
                    focus.clearFocus()
                    onBegin(trimmed)
                },
            )
            Spacer(Modifier.height(28.dp))
            Muted(text.onboardingDisclaimer)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun AnchorMark() {
    val text = uiText()
    val color = MaterialTheme.colorScheme.primary
    Canvas(
        modifier = Modifier
            .size(56.dp)
            .semantics { contentDescription = text.anchorMarkDescription },
    ) {
        val stroke = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
        val centerX = size.width / 2f
        drawCircle(
            color = color,
            radius = 7.dp.toPx(),
            center = Offset(centerX, 12.dp.toPx()),
            style = stroke,
        )
        drawLine(
            color,
            Offset(centerX, 19.dp.toPx()),
            Offset(centerX, 46.dp.toPx()),
            strokeWidth = 3.2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color,
            Offset(centerX - 12.dp.toPx(), 28.dp.toPx()),
            Offset(centerX + 12.dp.toPx(), 28.dp.toPx()),
            strokeWidth = 3.2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawArc(
            color = color,
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(centerX - 16.dp.toPx(), 32.dp.toPx()),
            size = Size(32.dp.toPx(), 22.dp.toPx()),
            style = stroke,
        )
    }
}
