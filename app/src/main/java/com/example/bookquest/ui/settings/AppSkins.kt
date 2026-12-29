package com.example.bookquest.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bookquest.ui.theme.BookQuestTheme
import com.example.bookquest.ui.theme.skinArtwork
import data.AppDatabase
import data.dao.PurchaseResult
import data.dao.SkinDao
import data.dao.SkinItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
private fun Header(title: String, balance: Int, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(end = 16.dp, top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold)
        CoinBadge(balance)
    }
}

@Composable
private fun Landscape(image: String, height: Int) {
    Image(painterResource(skinArtwork(image)), contentDescription = null,
        modifier = Modifier.fillMaxWidth().height(height.dp), contentScale = ContentScale.Crop)
}

@Composable
internal fun SkinShop(userId: Long, balance: Int, onSkins: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val active by remember(userId) {
        AppDatabase.get(context).skinDao().observeActive(userId)
    }.collectAsState(null)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("Shop", balance, onBack)
        Card(onClick = onSkins, modifier = Modifier.padding(horizontal = 16.dp),
            shape = RoundedCornerShape(22.dp)) {
            Landscape(active ?: "skin_default", 155)
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("App Skins", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Choose a look for your library.", style = MaterialTheme.typography.bodyMedium)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
            }
        }
    }
}

@Composable
internal fun AppSkins(
    userId: Long,
    balance: Int,
    onBack: () -> Unit,
    dao: SkinDao = AppDatabase.get(LocalContext.current).skinDao()
) {
    val skins by remember(userId, dao) { dao.observeSkins(userId) }.collectAsState(null)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var choice by rememberSaveable(userId) { mutableStateOf<Long?>(null) }
    var pending by rememberSaveable(userId) { mutableStateOf<Long?>(null) }
    var preview by rememberSaveable(userId) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var purchaseError by remember { mutableStateOf<String?>(null) }
    val list = skins.orEmpty()
    val current = list.find { it.active } ?: list.firstOrNull { it.owned }
    val picked = list.find { it.id == choice } ?: current
    val dialog = list.find { it.id == pending }

    fun notifyUser(text: String) {
        snackbar.currentSnackbarData?.dismiss()
        scope.launch { snackbar.showSnackbar(text) }
    }

    fun runAction(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (pending != null) purchaseError = "Purchase failed. No coins spent. Try again."
                else notifyUser("Could not save skin. Your previous skin is still active.")
            } finally {
                busy = false
            }
        }
    }

    if (preview && picked != null) {
        BackHandler { preview = false }
        SkinPreview(picked) { preview = false }
        return
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Header("App Skins", balance, onBack)
            if (skins == null) {
                CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            } else if (list.isEmpty()) {
                Text("No skins available.", Modifier.padding(16.dp))
            } else {
                val oneColumn = LocalDensity.current.fontScale > 1.25f
                LazyVerticalGrid(
                    columns = if (oneColumn) GridCells.Fixed(1) else GridCells.Adaptive(148.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(list, key = { it.id }, span = {
                        GridItemSpan(if (it.price == 0) maxLineSpan else 1)
                    }) { skin ->
                        SkinTile(skin, skin.id == picked?.id, !busy) {
                            snackbar.currentSnackbarData?.dismiss()
                            choice = skin.id
                        }
                    }
                }
                HorizontalDivider()
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { preview = true }, enabled = !busy && picked != null,
                        modifier = Modifier.heightIn(min = 48.dp)) { Text("Preview") }
                    Button(
                        onClick = {
                            if (picked != null) {
                                if (!picked.owned) {
                                    purchaseError = null
                                    pending = picked.id
                                } else runAction {
                                    dao.equip(userId, picked.id)
                                    choice = picked.id
                                    notifyUser("${picked.name} applied")
                                }
                            }
                        },
                        enabled = !busy && picked != null && !picked.active,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(when {
                            picked == null || picked.active -> "Apply"
                            !picked.owned -> "Buy ${picked.name}"
                            else -> "Apply ${picked.name}"
                        })
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp))
    }

    if (dialog != null) {
        val cancel = { if (!busy) pending = null }
        AlertDialog(
            onDismissRequest = cancel,
            title = { Text("Unlock ${dialog.name}?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = RoundedCornerShape(14.dp)) { Landscape(dialog.image, 116) }
                    Text("Price: ${dialog.price} coins", fontWeight = FontWeight.Bold)
                    Text("Your balance: $balance coins")
                    when {
                        balance < dialog.price -> Text("Not enough coins. You need ${dialog.price - balance} more.",
                            color = MaterialTheme.colorScheme.error)
                        purchaseError != null -> Text(purchaseError.orEmpty(), color = MaterialTheme.colorScheme.error)
                        else -> Text("You can apply this skin after purchase.")
                    }
                }
            },
            confirmButton = {
                Button(enabled = !busy && balance >= dialog.price && !dialog.owned, onClick = {
                    runAction {
                        val result = dao.purchase(userId, dialog.id, dialog.price)
                        pending = null
                        notifyUser(when (result) {
                            PurchaseResult.UNLOCKED -> "${dialog.name} unlocked."
                            PurchaseResult.OWNED -> "You already own this skin."
                            PurchaseResult.INSUFFICIENT -> "Not enough coins."
                            PurchaseResult.PRICE_CHANGED -> "The price changed. Please check again."
                        })
                    }
                }) { Text("Confirm") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = cancel) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SkinTile(item: SkinItem, chosen: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val wide = item.price == 0
    Surface(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth().semantics { selected = chosen },
        shape = RoundedCornerShape(18.dp), color = colors.surfaceContainerLow,
        border = if (chosen) BorderStroke(2.dp, colors.primary) else BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column {
            Box {
                Landscape(item.image, if (wide) 96 else 116)
                Surface(Modifier.align(Alignment.TopEnd).padding(8.dp),
                    color = if (item.active) colors.primary else colors.surface,
                    shape = RoundedCornerShape(50)) {
                    Row(Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (chosen || !item.owned) Icon(if (item.owned) Icons.Default.Check else Icons.Default.Lock,
                            null, Modifier.size(14.dp))
                        Text(when {
                            item.active -> "Active"
                            !item.owned -> "Locked"
                            chosen -> "Selected"
                            else -> "Owned"
                        }, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Column(Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(if (wide) "Free" else "${item.price} coins",
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SkinPreview(skin: SkinItem, close: () -> Unit) {
    BookQuestTheme(skin = skin.image) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(18.dp)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("${skin.name} · Preview", style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold)
                    Surface(shape = RoundedCornerShape(18.dp)) { Landscape(skin.image, 156) }
                    Text("The quiet library", fontFamily = FontFamily.Serif, fontSize = 28.sp)
                    Text("The last light of the day fell across the books. At the far end of the room, a small brass key lay on an open page.",
                        fontFamily = FontFamily.Serif, fontSize = 19.sp, lineHeight = 31.sp)
                    Text("Mara held it to the window. On its handle, someone had engraved a map of the mountains beyond the river.",
                        fontFamily = FontFamily.Serif, fontSize = 19.sp, lineHeight = 31.sp)
                    LinearProgressIndicator(progress = { .38f }, modifier = Modifier.fillMaxWidth())
                    Text("Page 19 of 50", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = close, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp)) {
                    Text("Close preview")
                }
            }
        }
    }
}
