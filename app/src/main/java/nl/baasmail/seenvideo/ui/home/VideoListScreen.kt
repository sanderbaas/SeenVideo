package nl.baasmail.seenvideo.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AddCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import nl.baasmail.seenvideo.data.local.VideoEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoListScreen(
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val isLoadingMore by viewModel.isLoadingMore.collectAsState()
    val userEmail by viewModel.userEmail.collectAsState()
    val accessToken by viewModel.accessToken.collectAsState()
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }

    // Auto-focus search input when search is opened
    LaunchedEffect(uiState.isSearchVisible) {
        if (uiState.isSearchVisible) {
            focusRequester.requestFocus()
        }
    }

    // Fetch token if logged in but no token yet
    LaunchedEffect(userEmail, accessToken) {
        if (userEmail != null && accessToken == null) {
            viewModel.fetchYouTubeToken(context)
        }
    }

    // Infinite scrolling logic
    val shouldLoadMore = remember {
        derivedStateOf {
            val lastVisibleItem = listState.layoutInfo.visibleItemsInfo.lastOrNull()
                ?: return@derivedStateOf false
            lastVisibleItem.index >= listState.layoutInfo.totalItemsCount - 5
        }
    }

    LaunchedEffect(shouldLoadMore.value) {
        if (shouldLoadMore.value && !isLoadingMore && !isRefreshing) {
            viewModel.loadMore()
        }
    }

    // Scroll to top when selection changes
    LaunchedEffect(uiState.selectedChannelId, uiState.isWatchLaterSelected) {
        listState.scrollToItem(0)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (userEmail == null) {
            Button(
                onClick = { viewModel.signIn(context) },
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                Text("Inloggen met Google voor Playlist Sync")
            }
        }

        // Expandable Search Bar and Duration Filter Pills
        AnimatedVisibility(
            visible = uiState.isSearchVisible,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                val selectedChannelName = uiState.channels.find { it.id == uiState.selectedChannelId }?.name
                val selectedGroupName = uiState.groups.find { it.id == uiState.selectedGroupId }?.name
                val searchPlaceholder = when {
                    selectedChannelName != null -> "Zoek in $selectedChannelName..."
                    selectedGroupName != null -> "Zoek in $selectedGroupName..."
                    uiState.isWatchLaterSelected -> "Zoek in Kijk later..."
                    else -> "Zoek video's in kanalen..."
                }

                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = { viewModel.onSearchQueryChange(it) },
                    placeholder = { Text(searchPlaceholder) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = "Zoeken")
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.clearSearchQuery() }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Wissen")
                                }
                            }
                            IconButton(onClick = { viewModel.setSearchVisible(false) }) {
                                Icon(Icons.Default.Close, contentDescription = "Sluiten")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { viewModel.searchYouTubeOnline() }),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .focusRequester(focusRequester)
                )

                if (uiState.isSearchingOnline) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    )
                }

                // Duration Filter Pills
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(DurationFilter.entries.toTypedArray()) { filter ->
                        FilterChip(
                            selected = uiState.selectedDurationFilter == filter,
                            onClick = { viewModel.selectDurationFilter(filter) },
                            label = { Text(filter.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.height(28.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        )
                    }
                }
            }
        }

        // Group Selection Pills (only if groups exist)
        if (uiState.groups.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = uiState.selectedGroupId == -1L,
                        onClick = { viewModel.selectGroup(-1L) },
                        label = { Text("Alles", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.height(28.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
                items(uiState.groups) { group ->
                    FilterChip(
                        selected = uiState.selectedGroupId == group.id,
                        onClick = { viewModel.selectGroup(group.id) },
                        label = { Text(group.name, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.height(28.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
            }
        }

        // Channel/Special Selection Pills
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Search button to the left of "Home"
            item {
                FilterChip(
                    selected = uiState.isSearchVisible,
                    onClick = { viewModel.toggleSearchVisible() },
                    label = {
                        Icon(
                            imageVector = if (uiState.isSearchVisible) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = if (uiState.isSearchVisible) "Sluit zoeken" else "Zoeken",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }

            item {
                FilterChip(
                    selected = uiState.selectedChannelId == null && !uiState.isWatchLaterSelected && !uiState.isSearchVisible,
                    onClick = {
                        viewModel.selectChannel(null)
                        viewModel.setSearchVisible(false)
                    },
                    label = { Text("Home") }
                )
            }

            item {
                FilterChip(
                    selected = uiState.isWatchLaterSelected,
                    onClick = { viewModel.selectWatchLater(!uiState.isWatchLaterSelected) },
                    label = { Text("Kijk later") }
                )
            }
            
            items(uiState.channels) { channel ->
                FilterChip(
                    selected = uiState.selectedChannelId == channel.id,
                    onClick = { viewModel.selectChannel(channel.id) },
                    label = { Text(channel.name) }
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier.weight(1f)
        ) {
            if (uiState.videos.isEmpty() && !isRefreshing && !uiState.isSearchingOnline) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (uiState.searchQuery.isNotEmpty() || uiState.selectedDurationFilter != DurationFilter.ALL) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            val filterText = buildString {
                                if (uiState.searchQuery.isNotEmpty()) append("'${uiState.searchQuery}' ")
                                if (uiState.selectedDurationFilter != DurationFilter.ALL) append("(${uiState.selectedDurationFilter.label})")
                            }
                            Text(
                                text = "Geen lokale video's gevonden $filterText",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.outline
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = { viewModel.searchYouTubeOnline() }) {
                                Icon(Icons.Default.Search, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Zoek op YouTube")
                            }
                        }
                    } else {
                        val message = when {
                            uiState.isWatchLaterSelected -> "Geen video's in Kijk later"
                            uiState.selectedChannelId != null -> "Geen video's gevonden voor dit kanaal"
                            uiState.channels.isEmpty() -> "Voeg een kanaal toe bij 'Kanalen'"
                            else -> "Geen video's om te tonen"
                        }
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(uiState.videos) { _, video ->
                    val channel = uiState.channels.find { it.id == video.channelId }
                    VideoItem(
                        video = video,
                        showThumbnail = channel?.showThumbnails ?: true,
                        blurTitle = channel?.blurTitles ?: false,
                        safeKeywords = channel?.safeKeywords ?: "",
                        relativeTime = viewModel.getRelativeTime(video.publishedAt),
                        onWatchedClick = { viewModel.markAsWatched(video.id, !video.isWatched) },
                        onWatchLaterClick = { viewModel.toggleWatchLater(video.id, video.watchLaterItemId == null) },
                        onPlayClick = { viewModel.playVideo(video) }
                    )
                }

                if ((uiState.searchQuery.isNotEmpty() || uiState.selectedDurationFilter != DurationFilter.ALL) && !uiState.isSearchingOnline) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            OutlinedButton(onClick = { viewModel.searchYouTubeOnline() }) {
                                Icon(Icons.Default.Search, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Zoek meer op YouTube")
                            }
                        }
                    }
                }

                if (isLoadingMore) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(32.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VideoItem(
    video: VideoEntity,
    showThumbnail: Boolean,
    blurTitle: Boolean,
    safeKeywords: String,
    relativeTime: String,
    onWatchedClick: () -> Unit,
    onWatchLaterClick: () -> Unit,
    onPlayClick: () -> Unit
) {
    var titleRevealed by remember(video.id) { mutableStateOf(false) }
    
    val safeWords = remember(safeKeywords) {
        safeKeywords.split(Regex("[,;]")).map { it.trim() }.filter { it.isNotEmpty() }
    }
    
    val shouldBlurTitle = blurTitle && !video.isWatched && !titleRevealed
    val textColor = MaterialTheme.colorScheme.onSurface

    val annotatedTitle = remember(video.title, safeWords, shouldBlurTitle, textColor) {
        if (!shouldBlurTitle) {
            AnnotatedString(video.title)
        } else {
            buildAnnotatedString {
                val title = video.title
                val matches = safeWords
                    .filter { it.isNotEmpty() }
                    .flatMap { word ->
                        val escapedWord = Regex.escape(word)
                        Regex(escapedWord, RegexOption.IGNORE_CASE).findAll(title).map { it.range }
                    }
                    .sortedBy { it.first }

                val mergedMatches = mutableListOf<IntRange>()
                if (matches.isNotEmpty()) {
                    var currentStart = matches[0].first
                    var currentEnd = matches[0].last
                    for (i in 1 until matches.size) {
                        if (matches[i].first <= currentEnd + 1) {
                            currentEnd = maxOf(currentEnd, matches[i].last)
                        } else {
                            mergedMatches.add(currentStart..currentEnd)
                            currentStart = matches[i].first
                            currentEnd = matches[i].last
                        }
                    }
                    mergedMatches.add(currentStart..currentEnd)
                }

                var currentPos = 0
                val redactedStyle = SpanStyle(
                    background = Color.Gray.copy(alpha = 0.4f), 
                    color = Color.Transparent
                )

                mergedMatches.forEach { range ->
                    if (range.first > currentPos) {
                        withStyle(style = redactedStyle) {
                            append(title.substring(currentPos, range.first))
                        }
                    }
                    withStyle(style = SpanStyle(fontWeight = FontWeight.Bold, color = textColor)) {
                        append(title.substring(range.first, range.last + 1))
                    }
                    currentPos = range.last + 1
                }
                
                if (currentPos < title.length) {
                    withStyle(style = redactedStyle) {
                        append(title.substring(currentPos))
                    }
                }
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clickable { onPlayClick() }
            ) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (video.isWatched) 0.5f else 1.0f)
                        .then(if (!showThumbnail) Modifier.blur(80.dp) else Modifier),
                    contentScale = ContentScale.Crop,
                    colorFilter = if (!showThumbnail) {
                        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
                    } else if (video.isWatched) {
                        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.5f) })
                    } else null
                )
                
                // Badges overlay
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    if (video.isWatched) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.7f),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = "BEKEKEN",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (video.duration.isNotEmpty()) {
                    Text(
                        text = video.duration,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .background(Color.Black.copy(alpha = 0.7f), shape = MaterialTheme.shapes.small)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            Row(
                modifier = Modifier
                    .padding(8.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = shouldBlurTitle) { titleRevealed = true }
                ) {
                    Text(
                        text = annotatedTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = if (video.isWatched) textColor.copy(alpha = 0.7f) else textColor
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = video.channelName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                        Spacer(Modifier.width(8.dp))
                        Text(text = "• $relativeTime", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                    }
                }
                
                // Watch Later Button
                IconButton(onClick = onWatchLaterClick) {
                    val (icon, tint) = when {
                        video.isWatched -> {
                            if (video.watchLaterItemId != null) Icons.Default.AddCircle to Color.LightGray
                            else Icons.Default.Add to Color.LightGray
                        }
                        video.watchLaterItemId != null -> {
                            Icons.Default.AddCircle to Color.LightGray
                        }
                        else -> {
                            Icons.Default.Add to Color(0xFF2196F3)
                        }
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = "Later bekijken",
                        tint = tint
                    )
                }

                // Watched Button
                IconButton(onClick = onWatchedClick) {
                    val (icon, tint) = when {
                        video.isWatched -> {
                            Icons.Default.CheckCircle to Color.LightGray
                        }
                        else -> {
                            Icons.Default.Check to Color(0xFF2196F3)
                        }
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = "Markeer als bekeken",
                        tint = tint
                    )
                }
            }
        }
    }
}
