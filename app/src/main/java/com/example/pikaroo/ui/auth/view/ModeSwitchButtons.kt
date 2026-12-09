package com.example.pikaroo.ui.auth.view

import com.example.pikaroo.common.ui.SecondaryButton
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.pikaroo.ui.auth.model.RoleMode
import com.example.pikaroo.ui.navigation.NavTestTags
import androidx.compose.ui.res.stringResource
import com.example.pikaroo.R

@StringRes
fun RoleMode.switchLabelRes(): Int = when (this) {
    RoleMode.SHOP -> R.string.mode_switch_to_shop
    RoleMode.DRIVER -> R.string.mode_switch_to_driver
    RoleMode.CUSTOMER -> R.string.mode_switch_to_customer
}

@Composable
fun ModeSwitchButtons(
    modes: List<RoleMode>,
    onSwitch: (RoleMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        modes.forEach { mode ->
            SecondaryButton(
                stringResource(mode.switchLabelRes()),
                { onSwitch(mode) },
                Modifier.fillMaxWidth().testTag(NavTestTags.switchTo(mode)),
            )
        }
    }
}
