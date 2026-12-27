package com.example.bookquest.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bookquest.R
import com.example.bookquest.ui.purchase.BookPurchaseDialog
import com.example.bookquest.ui.purchase.BookPurchaseViewModel
import data.BookPurchaseRules
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import data.AppDatabase
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import data.entity.ReadingProgressWithBook
import kotlin.math.roundToInt

private val motivationQuotes = listOf(
    "A book is a gift you can open again and again",
    "We read to know we are not alone",
    "The greatest gift is a passion for reading",
    "Books are a uniquely portable magic",
    "Books are lighthouses erected in the great sea of time",
    "Reading is to the mind what exercise is to the body",
    "A house without books is like a room without windows",
    "He that loves reading has everything within his reach",
)

//Testing data
private val englishLevels = listOf("A1", "A2", "B1", "B2", "C1", "C2")

@Composable
fun HomePage(
    modifier: Modifier = Modifier,
    userId: Long? = null,
    onBookClick: (Long) -> Unit = {},
    onPurchaseNotice: (String, Boolean) -> Unit = { _, _ -> }
){
    val quote = rememberSaveable { motivationQuotes.random() }
    val context = LocalContext.current
    val factory = remember(context, userId) { HomeViewModel.factory(context, userId) }
    val viewModel: HomeViewModel = viewModel(key = "home:${userId ?: "guest"}", factory = factory)
    val continueViewModel: ContinueReadingViewModel = viewModel(
        key = "continue:${userId ?: "guest"}",
        factory = remember(context, userId) { ContinueReadingViewModel.factory(context, userId) }
    )
    val purchaseViewModel: BookPurchaseViewModel = viewModel(
        key = "purchase:${userId ?: "guest"}",
        factory = remember(context, userId) { BookPurchaseViewModel.factory(context, userId) }
    )
    val continueItems by continueViewModel.items.collectAsState()
    // The saved progress of every book the user has opened, by book id
    val progressByBook = continueItems.associate { item ->
        item.progress.bookId to badgePercent(item.progress.progressPercent)
    }
    val removeError by continueViewModel.removeError.collectAsState()
    val unlockedBookIds by purchaseViewModel.unlockedBookIds.collectAsState()
    val coinBalance by purchaseViewModel.coinBalance.collectAsState()
    val pendingPurchaseBook by purchaseViewModel.pendingBook.collectAsState()
    val isPurchasing by purchaseViewModel.isPurchasing.collectAsState()
    val purchaseError by purchaseViewModel.errorMessage.collectAsState()

    val query by viewModel.query.collectAsState()
    val genre by viewModel.genre.collectAsState()
    val level by viewModel.level.collectAsState()
    val recommendationsOn by viewModel.recommendationsOn.collectAsState()
    val genreNames by viewModel.genreNames.collectAsState()
    val booksState by viewModel.booksState.collectAsState()

    val books = when (val state = booksState) {
        is BooksUiState.Success -> state.books
        else -> emptyList()
    }

// Used by the "no books" message
    val filtersActive = genre != null || level != null
    val showNoBooksMessage = booksState is BooksUiState.Success && books.isEmpty()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = modifier.fillMaxSize().padding(16.dp)
    ) {
        //Title & Coin Balance
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Book Quest", fontWeight = FontWeight.Bold, fontSize = 30.sp)
            if (userId != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "$coinBalance coins",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
        Text(
            text = quote,
            style = MaterialTheme.typography.bodyMedium,
            fontStyle = FontStyle.Italic,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )


        //Search Bar
        OutlinedTextField(
            value = query,
            onValueChange = { viewModel.onQueryChange(it) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search books, authors...") },
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.search_icon),
                    contentDescription = null

                )
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        )

        //Filter
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = recommendationsOn,
                onClick = { viewModel.onRecommendationsToggle() },
                label = { Text("Recommended") }
            )
            FilterDropdownChip("Genre", genreNames, genre) { viewModel.onGenreChange(it) }
            FilterDropdownChip("Level", englishLevels, level) { viewModel.onLevelChange(it) }
        }

        when (val state = booksState) {
            BooksUiState.Loading -> CircularProgressIndicator()
            is BooksUiState.Success -> Text(state.message, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            is BooksUiState.Error -> Button(onClick = viewModel::retry) { Text("Retry") }
        }
        if (viewModel.genreError.collectAsState().value) {
            Text("Could not load genres.", color = MaterialTheme.colorScheme.error)
            Button(onClick = viewModel::retry) { Text("Retry genres") }
        }
        //Book list
        LazyVerticalStaggeredGrid(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalItemSpacing = 24.dp,
            columns = StaggeredGridCells.Adaptive(minSize = 150.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (continueItems.isNotEmpty()) {
                item(key = "continue-section", span = StaggeredGridItemSpan.FullLine) {
                    ContinueReadingSection(
                        readingItems = continueItems,
                        errorMessage = removeError,
                        onBookClick = onBookClick,
                        onClearProgress = continueViewModel::clearProgress
                    )
                }
            }

            val state = booksState
            if (state is BooksUiState.Error) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    NoBooksMessage(
                        text = state.message,
                        hint = "Tap Retry to load books again."
                    )
                }
            }

            if (showNoBooksMessage) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    NoBooksMessage(
                        text = if (filtersActive) {
                            "No books match the selected criteria."
                        } else {
                            "No matching books were found."
                        },
                        hint = if (filtersActive) {
                            "Try a different genre or level, or choose \"All\"."
                        } else {
                            "Check the spelling, or search by a different title or author."
                        }
                    )
                }
            }

            items(
                items = books,
                key = { bookWithGenres -> bookWithGenres.book.id ?: 0L }
            ) { bookWithGenres ->

                // Take the pieces out of the combined object
                val book = bookWithGenres.book
                val genreNames = bookWithGenres.genres.map { genre -> genre.name }
                val isOwned = book.id != null && book.id in unlockedBookIds
                val isLocked = BookPurchaseRules.isLocked(book.price, isOwned)

                // Pass them to the card one by one
                BookBox(
                    coverPath = book.coverPath,
                    title = book.title,
                    author = book.author,
                    engLevel = book.level,
                    description = book.description,
                    genres = genreNames,
                    progress = book.id?.let { id -> progressByBook[id] } ?: 0,
                    price = book.price,
                    isLocked = isLocked,
                    onClick = {
                        if (isLocked) {
                            purchaseViewModel.requestPurchase(book)
                        } else {
                            book.id?.let(onBookClick)
                        }
                    }
                )
            }
        }
    }

    pendingPurchaseBook?.let { bookToBuy ->
        BookPurchaseDialog(
            book = bookToBuy,
            coinBalance = coinBalance,
            isPurchasing = isPurchasing,
            errorMessage = purchaseError,
            onConfirm = {
                purchaseViewModel.confirmPurchase { result ->
                    onPurchaseNotice(
                        "Unlocked \"${result.bookTitle}\" · -${result.pricePaid} coins",
                        false
                    )
                }
            },
            onCancel = purchaseViewModel::cancelPurchase
        )
    }
}

@Composable
private fun FilterDropdownChip(
    label: String,
    options: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        FilterChip(
            selected = selected != null,
            onClick = { expanded = true },
            label = { Text("${selected ?: label} ▾") }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("All") },
                onClick = { onSelect(null); expanded = false }
            )
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = { onSelect(option); expanded = false }
                )
            }
        }
    }
}

// The number shown on the badge. 0 means "no badge".
// A book that was started always shows at least 1%.
private fun badgePercent(progressPercent: Double): Int {
    if (progressPercent <= 0.0) return 0

    return progressPercent.roundToInt().coerceAtLeast(1)
}

@Composable
fun BookBox(
    modifier: Modifier = Modifier,
    coverPath: String = "",
    engLevel: String = "C1",
    progress: Int = 0,
    title: String = "",
    author: String = "",
    genres: List<String> = listOf("Self-help"),
    description: String = "",
    price: Int = 0,
    isLocked: Boolean = false,
    onClick: () -> Unit = {}
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box (
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
            ){
                //Image Cover
                AsyncImage(
                    model = "file:///android_asset/$coverPath",
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(R.drawable.sample_cover),
                    error = painterResource(R.drawable.sample_cover),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(12.dp))
                )
                if (isLocked) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.30f))
                    )
                    LockedPriceBadge(
                        price = price,
                        modifier = Modifier.align(Alignment.TopStart)
                    )
                }
                if (progress != 0) {
                    ImageBadge("$progress%", Modifier.align(Alignment.BottomStart))
                }
                ImageBadge(engLevel, Modifier.align(Alignment.BottomEnd))
            }

            //Title
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            //Author
            Text(
                text = "By $author",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            //Genres
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                genres.forEach { genreName ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = genreName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(
                                horizontal = 8.dp,
                                vertical = 2.dp
                            )
                        )
                    }
                }
            }

            //Description
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LockedPriceBadge(price: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.padding(6.dp),
        shape = RoundedCornerShape(8.dp),
        color = Color(0xCC1E1E1E)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = "Locked book",
                tint = Color(0xFFFFD54F),
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "$price coins",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFFD54F)
            )
        }
    }
}

@Composable
private fun ImageBadge(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.padding(6.dp),
        shape = RoundedCornerShape(8.dp),
        color = Color.Black.copy(alpha = 0.65f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun NoBooksMessage(
    text: String,
    hint: String,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 48.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = hint,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ContinueReadingSection(
    readingItems: List<ReadingProgressWithBook>,
    errorMessage: String?,
    onBookClick: (Long) -> Unit,
    onClearProgress: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    // The book the user tapped X on, waiting for their confirmation
    var itemToClear by remember { mutableStateOf<ReadingProgressWithBook?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Continue Your Quest!",
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp
        )

        HorizontalDivider(
            thickness = 2.dp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth(0.5f)
        )

        if (errorMessage != null) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(
                items = readingItems,
                key = { item -> item.progress.bookId }
            ) { item ->
                ContinueBookCard(
                    item = item,
                    onClick = { onBookClick(item.progress.bookId) },
                    onClearClick = { itemToClear = item }
                )
            }
        }

        HorizontalDivider(
            thickness = 2.dp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth()
        )
    }

    itemToClear?.let { item ->
        AlertDialog(
            onDismissRequest = { itemToClear = null },
            title = { Text("Remove from Continue Your Quest?") },
            text = {
                Text(
                    "Your saved chapter, page and text size for \"${item.book.title}\" " +
                            "will be deleted. The book stays in the library and will start " +
                            "from Chapter 1 next time."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearProgress(item.progress.bookId)
                        itemToClear = null
                    }
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToClear = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ContinueBookCard(
    item: ReadingProgressWithBook,
    onClick: () -> Unit,
    onClearClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val book = item.book
    val progress = item.progress

    Card(
        onClick = onClick,
        modifier = modifier.width(130.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box {
                AsyncImage(
                    model = "file:///android_asset/${book.coverPath}",
                    contentDescription = book.title,
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(R.drawable.sample_cover),
                    error = painterResource(R.drawable.sample_cover),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(12.dp))
                )
                val shownPercent = badgePercent(progress.progressPercent)
                if (shownPercent != 0) {
                    ImageBadge("$shownPercent%", Modifier.align(Alignment.BottomStart))
                }
                ImageBadge(book.level, Modifier.align(Alignment.BottomEnd))
                // Small round X on the top-right of the cover
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(32.dp)
                        .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                        .clickable(onClick = onClearClick)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Remove ${book.title} from Continue Your Quest",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = book.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // The saved position, counted from 1 for people
            Text(
                text = "Chapter ${progress.chapterIndex + 1} · Page ${progress.pageIndex + 1}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}