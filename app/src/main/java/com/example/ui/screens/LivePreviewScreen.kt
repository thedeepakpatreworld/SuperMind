package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Javascript
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Preview
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.ProjectFileEntity
import com.example.domain.model.ProjectType
import com.example.ui.components.EmptyPanelState
import com.example.ui.components.IdeCard
import com.example.ui.components.TagBadge
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberCyanDim
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DevMindUiState

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LivePreviewScreen(
    state: DevMindUiState,
    onOpenCodeTab: () -> Unit,
    onCreateHtmlStarter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val htmlFiles = remember(state.files) {
        state.files.filter {
            val ext = it.path.substringAfterLast('.', "").lowercase()
            ext == "html" || ext == "htm" || ext == "svg"
        }
    }
    var selectedHtmlId by remember(htmlFiles) {
        mutableStateOf(htmlFiles.firstOrNull()?.id)
    }
    var jsEnabled by remember { mutableStateOf(true) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    val activeHtmlFile = htmlFiles.firstOrNull { it.id == selectedHtmlId } ?: htmlFiles.firstOrNull()
    val project = state.activeProject

    // Assemble inline CSS/JS siblings when previewing an HTML document
    val renderedHtml = remember(activeHtmlFile, state.files, state.editorBuffer, state.selectedFileId, reloadNonce) {
        if (activeHtmlFile == null) ""
        else {
            val raw = if (activeHtmlFile.id == state.selectedFileId) state.editorBuffer else activeHtmlFile.content
            if (activeHtmlFile.path.endsWith(".svg", ignoreCase = true)) {
                "<!DOCTYPE html><html><body style='margin:0;background:#0A0D12;display:flex;align-items:center;justify-content:center;min-height:100vh;'>$raw</body></html>"
            } else {
                inlineLocalAssets(raw, state.files)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Preview Header Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CarbonSurface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeHtmlFile?.path ?: "Live Artifact Preview",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = if (activeHtmlFile != null) "Sandboxed WebView (no external network)" else "Project blueprint & code snapshot",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            if (activeHtmlFile != null) {
                IconButton(
                    onClick = { jsEnabled = !jsEnabled; reloadNonce++ },
                    modifier = Modifier.testTag("preview_toggle_js_button")
                ) {
                    Icon(
                        Icons.Outlined.Javascript,
                        contentDescription = if (jsEnabled) "Disable JavaScript" else "Enable JavaScript",
                        tint = if (jsEnabled) EmeraldPulse else TextMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(
                    onClick = { reloadNonce++ },
                    modifier = Modifier.testTag("preview_reload_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Reload preview", tint = CyberCyan, modifier = Modifier.size(20.dp))
                }
            }
        }

        if (htmlFiles.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CarbonSurface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                htmlFiles.forEach { file ->
                    val selected = file.id == activeHtmlFile?.id
                    FilterChip(
                        selected = selected,
                        onClick = { selectedHtmlId = file.id },
                        label = { Text(file.path.substringAfterLast('/'), style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyberCyanDim,
                            selectedLabelColor = CyberCyan,
                            containerColor = SlateElevated,
                            labelColor = TextSecondary
                        )
                    )
                }
            }
        }

        HorizontalDivider(color = HairlineBorder)

        if (activeHtmlFile != null) {
            // Real Sandboxed WebView Preview
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val scheme = request?.url?.scheme?.lowercase()
                                return scheme != "about" && scheme != "data"
                            }
                        }
                        settings.apply {
                            javaScriptEnabled = jsEnabled
                            allowFileAccess = false
                            allowContentAccess = false
                            blockNetworkLoads = true
                            domStorageEnabled = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            cacheMode = WebSettings.LOAD_NO_CACHE
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                        }
                        setBackgroundColor(android.graphics.Color.parseColor("#0A0D12"))
                    }
                },
                update = { webView ->
                    val renderKey = Triple(renderedHtml, jsEnabled, reloadNonce)
                    if (webView.tag != renderKey) {
                        webView.tag = renderKey
                        webView.settings.javaScriptEnabled = jsEnabled
                        webView.loadDataWithBaseURL(
                            null,
                            renderedHtml,
                            "text/html",
                            "UTF-8",
                            null
                        )
                    }
                },
                onRelease = { webView ->
                    webView.stopLoading()
                    webView.loadUrl("about:blank")
                    webView.destroy()
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("live_preview_webview")
            )
        } else {
            // Rich Structured Preview for Native / Backend / Game / AI Projects
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    IdeCard(borderColor = CyberCyan.copy(alpha = 0.35f)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TagBadge(
                                    text = project?.let { ProjectType.fromName(it.type).shortLabel.uppercase() } ?: "PROJECT",
                                    color = CyberCyan,
                                    containerColor = CyberCyanDim
                                )
                                TagBadge(
                                    text = "${state.files.size} FILES",
                                    color = EmeraldPulse,
                                    containerColor = EmeraldPulse.copy(alpha = 0.14f)
                                )
                            }
                            Text(
                                text = project?.name ?: "No Project Selected",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = project?.stack.orEmpty(),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = CyberCyan
                            )
                            if (!project?.architectureSummary.isNullOrBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = project.architectureSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            } else if (!project?.description.isNullOrBlank()) {
                                Text(
                                    text = project.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                val selectedFile = state.selectedFile
                if (selectedFile != null) {
                    item {
                        IdeCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = selectedFile.path,
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = TextPrimary
                                    )
                                    TagBadge(selectedFile.language.uppercase(), AmberSignal, AmberSignal.copy(alpha = 0.14f))
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ObsidianVoid,
                                    border = BorderStroke(1.dp, HairlineBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = state.editorBuffer.lines().take(36).joinToString("\n")
                                            .ifBlank { "// Empty file" },
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.5.sp,
                                            lineHeight = 16.sp
                                        ),
                                        color = TextSecondary,
                                        modifier = Modifier
                                            .horizontalScroll(rememberScrollState())
                                            .padding(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    IdeCard {
                        EmptyPanelState(
                            icon = Icons.Outlined.Preview,
                            title = "Add an HTML Preview File",
                            subtitle = "Create an index.html file to render interactive UI, dashboards, or canvas games inside the sandboxed live WebView."
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = onCreateHtmlStarter,
                                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f)),
                                    modifier = Modifier.testTag("preview_create_html_button")
                                ) {
                                    Text("Create index.html", color = CyberCyan)
                                }
                                OutlinedButton(
                                    onClick = onOpenCodeTab,
                                    border = BorderStroke(1.dp, HairlineBorder)
                                ) {
                                    Icon(Icons.Outlined.Code, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Code", color = TextPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun inlineLocalAssets(html: String, files: List<ProjectFileEntity>): String {
    var result = html
    files.forEach { file ->
        val name = file.path.substringAfterLast('/')
        when {
            file.path.endsWith(".css", ignoreCase = true) -> {
                val linkRegex = Regex("""<link[^>]*href=["'](?:\./)?${Regex.escape(name)}["'][^>]*>""", RegexOption.IGNORE_CASE)
                if (linkRegex.containsMatchIn(result)) {
                    result = linkRegex.replace(result, "<style>${file.content}</style>")
                }
            }
            file.path.endsWith(".js", ignoreCase = true) -> {
                val scriptRegex = Regex("""<script[^>]*src=["'](?:\./)?${Regex.escape(name)}["'][^>]*>\s*</script>""", RegexOption.IGNORE_CASE)
                if (scriptRegex.containsMatchIn(result)) {
                    result = scriptRegex.replace(result, "<script>${file.content}</script>")
                }
            }
        }
    }
    return result
}
