package com.stockify.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stockify.app.R

/** `avatarKey` dari server = nama ikon Lucide. Avatar baru dari server tampil sebagai kucing. */
fun avatarIcon(key: String) = when (key) {
    "dog" -> R.drawable.ic_dog
    "bird" -> R.drawable.ic_bird
    "rabbit" -> R.drawable.ic_rabbit
    "squirrel" -> R.drawable.ic_squirrel
    "turtle" -> R.drawable.ic_turtle
    "fish" -> R.drawable.ic_fish
    "panda" -> R.drawable.ic_panda
    else -> R.drawable.ic_cat
}

/** Hiasan: nama pemiliknya selalu ditulis di sampingnya. */
@Composable
fun Avatar(key: String, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    Box(
        modifier.size(size).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(avatarIcon(key)),
            contentDescription = null,
            modifier = Modifier.size(size / 2),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}
