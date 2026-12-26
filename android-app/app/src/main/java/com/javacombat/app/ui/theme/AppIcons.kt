package com.javacombat.app.ui.theme

import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.ExpandLess
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore1
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.Filter
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Help
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Layers
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Tasks
import top.yukonga.miuix.kmp.icon.symbol.VolumeOff
import top.yukonga.miuix.kmp.icon.symbol.VolumeUp
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector

/**
 * Cached HyperOS variable-symbol icon registry backed by Miuix 0.9.5-rc06 `miuix-icons-symbol`.
 * Centralizing conversion avoids allocating ImageVectors repeatedly during recomposition.
 */
object AppIcons {
    private val weight = SymbolWeights.Medium

    val Add: ImageVector by lazy { MiuixIcons.Symbol.Add.toImageVector(weight = weight) }
    val ChevronBackward: ImageVector by lazy { MiuixIcons.Symbol.ChevronBackward.toImageVector(weight = weight) }
    val ChevronForward: ImageVector by lazy { MiuixIcons.Symbol.ChevronForward.toImageVector(weight = weight) }
    val Close: ImageVector by lazy { MiuixIcons.Symbol.Close1.toImageVector(weight = weight) }
    val Delete: ImageVector by lazy { MiuixIcons.Symbol.Delete.toImageVector(weight = weight) }
    val ExpandLess: ImageVector by lazy { MiuixIcons.Symbol.ExpandLess.toImageVector(weight = weight) }
    val ExpandMore: ImageVector by lazy { MiuixIcons.Symbol.ExpandMore1.toImageVector(weight = weight) }
    val Favorites: ImageVector by lazy { MiuixIcons.Symbol.Favorites.toImageVector(weight = weight) }
    val FavoritesFill: ImageVector by lazy { MiuixIcons.Symbol.FavoritesFill.toImageVector(weight = weight) }
    val Filter: ImageVector by lazy { MiuixIcons.Symbol.Filter.toImageVector(weight = weight) }
    val GridView: ImageVector by lazy { MiuixIcons.Symbol.GridView.toImageVector(weight = weight) }
    val Help: ImageVector by lazy { MiuixIcons.Symbol.Help.toImageVector(weight = weight) }
    val Home: ImageVector by lazy { MiuixIcons.Symbol.HomeScreen.toImageVector(weight = weight) }
    val Info: ImageVector by lazy { MiuixIcons.Symbol.Info.toImageVector(weight = weight) }
    val Layers: ImageVector by lazy { MiuixIcons.Symbol.Layers.toImageVector(weight = weight) }
    val ListView: ImageVector by lazy { MiuixIcons.Symbol.ListView.toImageVector(weight = weight) }
    val Notes: ImageVector by lazy { MiuixIcons.Symbol.Notes.toImageVector(weight = weight) }
    val Play: ImageVector by lazy { MiuixIcons.Symbol.Play.toImageVector(weight = weight) }
    val Reset: ImageVector by lazy { MiuixIcons.Symbol.Reset.toImageVector(weight = weight) }
    val Search: ImageVector by lazy { MiuixIcons.Symbol.Search.toImageVector(weight = weight) }
    val Tasks: ImageVector by lazy { MiuixIcons.Symbol.Tasks.toImageVector(weight = weight) }
    val VolumeOff: ImageVector by lazy { MiuixIcons.Symbol.VolumeOff.toImageVector(weight = weight) }
    val VolumeUp: ImageVector by lazy { MiuixIcons.Symbol.VolumeUp.toImageVector(weight = weight) }
}
