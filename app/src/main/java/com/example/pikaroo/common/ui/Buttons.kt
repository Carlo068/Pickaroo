package com.example.pikaroo.common.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.pikaroo.ui.theme.link
import com.example.pikaroo.ui.theme.pikarooButtonColors
import com.example.pikaroo.ui.theme.pikarooOutlinedButtonColors
import com.example.pikaroo.ui.theme.pikarooTextButtonColors

private val ButtonMinHeight = 48.dp

/** The one orange button of a screen. While [loading] it shows progress and ignores taps. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    Button(onClick, modifier.heightIn(min = ButtonMinHeight), enabled = enabled && !loading, colors = pikarooButtonColors()) {
        ButtonLabel(text, loading)
    }
}

/** A filled but neutral button, for actions repeated in a list. */
@Composable
fun TonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    FilledTonalButton(onClick, modifier.heightIn(min = ButtonMinHeight), enabled = enabled && !loading) {
        ButtonLabel(text, loading)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    OutlinedButton(
        onClick,
        modifier.heightIn(min = ButtonMinHeight),
        enabled = enabled && !loading,
        colors = pikarooOutlinedButtonColors(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        ButtonLabel(text, loading)
    }
}

@Composable
fun LinkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    color: Color = MaterialTheme.colorScheme.link,
) {
    TextButton(onClick, modifier.heightIn(min = ButtonMinHeight), enabled = enabled && !loading, colors = pikarooTextButtonColors(color)) {
        ButtonLabel(text, loading)
    }
}

@Composable
private fun ButtonLabel(text: String, loading: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(18.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, textAlign = TextAlign.Center)
    }
}
