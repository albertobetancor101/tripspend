package com.tripspend.app.ui.common

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tripspend.app.R
import com.tripspend.app.domain.model.Category

/**
 * Aspecto de cada categoría. Siempre se muestra icono + texto (o descripción accesible),
 * nunca solo el color. Los colores tienen contraste suficiente con el icono blanco.
 */
val Category.icon: ImageVector
    get() = when (this) {
        Category.FOOD -> Icons.Filled.Restaurant
        Category.TRANSPORT -> Icons.Filled.DirectionsBus
        Category.LODGING -> Icons.Filled.Hotel
        Category.LEISURE -> Icons.Filled.TheaterComedy
        Category.SHOPPING -> Icons.Filled.ShoppingBag
    }

val Category.color: Color
    get() = when (this) {
        Category.FOOD -> Color(0xFFC43E00)
        Category.TRANSPORT -> Color(0xFF1565C0)
        Category.LODGING -> Color(0xFF6A1B9A)
        Category.LEISURE -> Color(0xFFAD1457)
        Category.SHOPPING -> Color(0xFF2E7D32)
    }

@get:StringRes
val Category.labelRes: Int
    get() = when (this) {
        Category.FOOD -> R.string.category_food
        Category.TRANSPORT -> R.string.category_transport
        Category.LODGING -> R.string.category_lodging
        Category.LEISURE -> R.string.category_leisure
        Category.SHOPPING -> R.string.category_shopping
    }

/** Icono circular de la categoría. Lleva descripción accesible salvo que se indique null. */
@Composable
fun CategoryBadge(
    category: Category,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    contentDescription: String? = stringResource(R.string.cd_category, stringResource(category.labelRes)),
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(category.color),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = category.icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.padding(size / 5),
        )
    }
}
