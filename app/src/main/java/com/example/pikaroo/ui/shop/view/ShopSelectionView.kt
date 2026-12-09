package com.example.pikaroo.ui.shop.view

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.heightIn
import com.example.pikaroo.common.ui.PrimaryButton
import com.example.pikaroo.common.ui.ListSkeleton
import com.example.pikaroo.common.ui.ErrorState
import com.example.pikaroo.common.ui.EmptyState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pikaroo.R
import com.example.pikaroo.common.ui.PickarooWordmark
import com.example.pikaroo.ui.shop.viewmodel.ShopSelectionViewModel
import com.example.pikaroo.ui.theme.PillShape

object ShopSelectionScreenTags {
    const val CONTINUE = "onboarding_shop_continue"
    fun option(id: String) = "onboarding_shop_option_$id"
}

@Composable
fun ShopSelectionView(
    onBack: () -> Unit,
    onContinue: () -> Unit,
    viewModel: ShopSelectionViewModel = viewModel(factory = ShopSelectionViewModel.Factory),
) {
    val state by viewModel.state.collectAsState()
    var askToChoose by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Centred column so tablets do not stretch the list across the whole width.
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.background(MaterialTheme.colorScheme.secondaryContainer, PillShape),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.shop_selection_back))
                }
                Spacer(Modifier.weight(1f))
                PickarooWordmark(Modifier.padding(end = 8.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.shop_selection_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.shop_selection_description),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))

            when {
                state.isLoading -> ListSkeleton(Modifier.weight(1f))
                state.error != null -> ErrorState(state.error!!, viewModel::loadShops, Modifier.weight(1f))
                state.shops.isEmpty() -> EmptyState(
                    title = stringResource(R.string.shop_picker_empty_title),
                    message = stringResource(R.string.shop_picker_empty),
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.LocationOn,
                    actionLabel = stringResource(R.string.common_retry),
                    onAction = viewModel::loadShops,
                    primaryAction = false,
                )
                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.shops, key = { it.id }) { shop ->
                        val selected = shop.id == state.selectedShopId
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .selectable(selected, role = Role.RadioButton) { viewModel.select(shop) }
                                .testTag(ShopSelectionScreenTags.option(shop.id)),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(
                                if (selected) 2.dp else 1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(shop.name, style = MaterialTheme.typography.titleSmall)
                                    if (shop.address.isNotBlank()) {
                                        Text(
                                            shop.address,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                RadioButton(selected = selected, onClick = null)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            if (askToChoose && state.selectedShopId == null) {
                Text(
                    stringResource(R.string.shop_selection_required),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                Spacer(Modifier.height(8.dp))
            }
            // Without shops to choose from, the list above explains why and how to try again.
            PrimaryButton(
                stringResource(R.string.shop_selection_continue),
                { if (state.selectedShopId == null) askToChoose = true else onContinue() },
                Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(ShopSelectionScreenTags.CONTINUE),
                enabled = !state.isLoading && (state.selectedShopId != null || state.shops.isNotEmpty()),
            )
        }
    }
}
