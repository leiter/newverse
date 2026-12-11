package com.together.newverse.ui.kit

import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

/**
 * An icon named by key, so a spec stays plain data that could come from the server.
 * Resolved by [KitIcons]; an unknown key draws nothing rather than failing, since a
 * newer server may name an icon this app does not have yet.
 */
@Serializable
data class IconRef(val key: String)

/** The one registry of icons a spec may name. Add a key here to make it usable. */
object KitIcons {
    private val icons: Map<String, ImageVector> by lazy {
        mapOf(
            "add" to Icons.Default.Add,
            "cart" to Icons.Default.ShoppingCart,
            "check" to Icons.Default.Check,
            "delete" to Icons.Default.Delete,
            "email" to Icons.Default.Email,
            "message" to Icons.AutoMirrored.Filled.Message,
            "location" to Icons.Default.LocationOn,
            "lock" to Icons.Default.Lock,
            "phone" to Icons.Default.Phone,
            "search" to Icons.Default.Search,
            "person" to Icons.Default.Person,
            "calendar" to Icons.Default.DateRange,
            "notifications" to Icons.Default.Notifications,
            "warning" to Icons.Default.Warning,
            "close" to Icons.Default.Close,
            "clear" to Icons.Default.Clear,
            "edit" to Icons.Default.Edit,
            "back" to Icons.AutoMirrored.Filled.ArrowBack,
            "more" to Icons.Default.MoreVert,
            "info" to Icons.Default.Info,
            "add-circle" to Icons.Default.AddCircle,
            "send" to Icons.AutoMirrored.Filled.Send,
            "remove" to Icons.Default.Remove,
            "refresh" to Icons.Default.Refresh,
            "expand-more" to Icons.Default.ExpandMore,
            "expand-less" to Icons.Default.ExpandLess,
            "contacts" to Icons.Default.Contacts,
            "sort" to Icons.AutoMirrored.Filled.Sort,
            "next" to Icons.AutoMirrored.Filled.KeyboardArrowRight,
            "previous" to Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            "list" to Icons.AutoMirrored.Filled.List,
            "favorite" to Icons.Default.Favorite,
            "favorite-border" to Icons.Default.FavoriteBorder,
            "share" to Icons.Default.Share,
            "scale" to Icons.Default.Scale,
            "dropdown" to Icons.Default.ArrowDropDown,
        )
    }

    val keys: Set<String> get() = icons.keys

    fun resolve(ref: IconRef?): ImageVector? = ref?.let { icons[it.key] }
}

/** A colour role a spec may ask for, resolved from the theme; never a colour value. */
@Serializable
enum class KitTone { Primary, Secondary, Tertiary, Neutral, Negative }

/** The tone as a foreground colour that holds contrast on the surface. */
@Composable
fun KitTone.color(): Color = with(MaterialTheme.colorScheme) {
    when (this@color) {
        KitTone.Primary -> primary
        KitTone.Secondary -> secondary
        KitTone.Tertiary -> tertiary
        KitTone.Neutral -> onSurfaceVariant
        KitTone.Negative -> error
    }
}
