package com.example.pikaroo.common.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import com.example.pikaroo.R

@Composable
fun PickarooWordmark(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.pickaroo_wordmark),
        contentDescription = stringResource(R.string.pickaroo_logo_description),
        contentScale = ContentScale.Fit,
        modifier = modifier.width(112.dp).height(28.dp),
    )
}

@Composable
fun PickarooWordmarkWhite(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.pickaroo_wordmark_white),
        contentDescription = stringResource(R.string.pickaroo_logo_description),
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}

@Composable
fun PickarooKangaroo(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.pickaroo_kangaroo),
        contentDescription = stringResource(R.string.pickaroo_logo_description),
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}
