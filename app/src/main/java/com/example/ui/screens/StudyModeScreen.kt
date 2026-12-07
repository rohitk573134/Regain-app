package com.example.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.MainUiState

object StudyModeFilter {

    private val blockedSubstrings = listOf(
        "/shorts",
        "instagram.com",
        "tiktok.com",
        "reddit.com",
        "facebook.com",
        "x.com/",
        "twitter.com"
    )

    fun isBlockedStudyUrl(url: String): Boolean {
        val lower = url.lowercase()
        return blockedSubstrings.any { lower.contains(it) }
    }

    fun buildYoutubeSearchUrl(query: String): String {
        val trimmed = query.trim().ifEmpty { "computer science lecture" }
        return "https://m.youtube.com/results?search_query=${Uri.encode(trimmed)}"
    }

    const val DISTRACTION_HIDE_JS = """
        (function() {
            var css = 'ytm-reel-shelf-renderer, ytm-pivot-bar-renderer, ytm-comments-entry-point-header-renderer, ytm-item-section-renderer[section-identifier="related-items"] { display: none !important; }';
            var style = document.getElementById('focusflow-study-css');
            if (!style) {
                style = document.createElement('style');
                style.id = 'focusflow-study-css';
                style.type = 'text/css';
                style.appendChild(document.createTextNode(css));
                document.head.appendChild(style);
            }
        })();
    """
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyModeScreen(
    uiState: MainUiState,
    onAddChannel: (String) -> Unit,
    onRemoveChannel: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val channels = remember(uiState.preferences.studyChannelsCsv) {
        uiState.preferences.studyChannelsCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    var searchQuery by remember { mutableStateOf("") }
    var activeChannel by remember { mutableStateOf(channels.firstOrNull() ?: "3Blue1Brown") }
    var targetUrl by remember {
        mutableStateOf(StudyModeFilter.buildYoutubeSearchUrl(channels.firstOrNull() ?: "study lecture"))
    }
    var blockedNotice by remember { mutableStateOf<String?>(null) }
    var showAddChannelDialog by remember { mutableStateOf(false) }

    if (showAddChannelDialog) {
        var newChannel by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddChannelDialog = false },
            title = { Text("Add Study Channel") },
            text = {
                OutlinedTextField(
                    value = newChannel,
                    onValueChange = { newChannel = it },
                    label = { Text("Channel or topic name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("study_add_channel_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newChannel.isNotBlank()) {
                            onAddChannel(newChannel)
                            activeChannel = newChannel.trim()
                            targetUrl = StudyModeFilter.buildYoutubeSearchUrl(newChannel)
                        }
                        showAddChannelDialog = false
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddChannelDialog = false }) { Text("Cancel") }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("YouTube Study Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Shorts, homepage & comments hidden",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("study_mode_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search lectures or tutorials...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("study_search_input")
                )
                IconButton(
                    onClick = {
                        if (searchQuery.isNotBlank()) {
                            blockedNotice = null
                            targetUrl = StudyModeFilter.buildYoutubeSearchUrl(searchQuery)
                        }
                    },
                    modifier = Modifier.testTag("study_search_go")
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search lectures")
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(channels, key = { it }) { channel ->
                    FilterChip(
                        selected = activeChannel == channel,
                        onClick = {
                            activeChannel = channel
                            blockedNotice = null
                            targetUrl = StudyModeFilter.buildYoutubeSearchUrl(channel)
                        },
                        label = { Text(channel) },
                        trailingIcon = {
                            if (channels.size > 1) {
                                IconButton(
                                    onClick = { onRemoveChannel(channel) },
                                    modifier = Modifier.size(18.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Remove $channel",
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        },
                        modifier = Modifier.testTag("study_channel_$channel")
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = { showAddChannelDialog = true },
                        leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Channel") },
                        modifier = Modifier.testTag("study_add_channel_chip")
                    )
                }
            }

            blockedNotice?.let { notice ->
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            StudyYouTubeWebView(
                urlToLoad = targetUrl,
                onBlockedFeed = {
                    blockedNotice = "Shorts and distracting feeds are blocked inside Study Mode."
                }
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun StudyYouTubeWebView(
    urlToLoad: String,
    onBlockedFeed: () -> Unit
) {
    var lastLoadedUrl by remember { mutableStateOf("") }
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val nextUrl = request?.url?.toString().orEmpty()
                        if (StudyModeFilter.isBlockedStudyUrl(nextUrl)) {
                            onBlockedFeed()
                            return true
                        }
                        return false
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        view?.evaluateJavascript(StudyModeFilter.DISTRACTION_HIDE_JS, null)
                    }
                }
            }
        },
        update = { webView ->
            if (urlToLoad != lastLoadedUrl) {
                lastLoadedUrl = urlToLoad
                webView.loadUrl(urlToLoad)
            }
        },
        modifier = Modifier.fillMaxSize().testTag("study_mode_webview")
    )
}
