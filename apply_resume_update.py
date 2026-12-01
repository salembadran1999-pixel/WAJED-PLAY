from pathlib import Path
import re
import shutil

root = Path("app/src/main/java/com/goldeniptv/player")

player = root / "ui/screens/PlayerScreen.kt"
app = root / "ui/screens/GoldenApp.kt"
vm = root / "ui/viewmodel/GoldenViewModel.kt"

files = [player, app, vm]
for f in files:
    if not f.exists():
        raise SystemExit(f"Missing file: {f}")
    shutil.copy2(f, str(f) + ".before-resume")

p = player.read_text()
a = app.read_text()
v = vm.read_text()

def replace_once(text, old, new, label):
    count = text.count(old)
    if count != 1:
        raise RuntimeError(f"{label}: expected 1 match, found {count}")
    return text.replace(old, new, 1)

# Player callbacks
p = replace_once(
    p,
    "    onBack: () -> Unit,\n    nextEpisode:",
    "    onBack: () -> Unit,\n    onClearProgress: (MediaItem) -> Unit = {},\n    onCompleted: (MediaItem) -> Unit = {},\n    nextEpisode:",
    "Player callbacks"
)

# Resume dialog state and completion state
p = replace_once(
    p,
    "    var durationMs by remember { mutableStateOf(0L) }",
    """    var durationMs by remember { mutableStateOf(0L) }
    var showResumePrompt by remember(item.sourceKey, item.id, item.streamUrl) {
        mutableStateOf(resumePositionMs > 5_000L)
    }
    var playbackCompleted by remember(item.sourceKey, item.id, item.streamUrl) {
        mutableStateOf(false)
    }""",
    "Resume state"
)

# Do not autoplay before the user chooses
p = replace_once(
    p,
    """        if (resumePositionMs > 5_000L) player.seekTo(resumePositionMs)
        player.playWhenReady = true
        player.prepare()""",
    """        if (resumePositionMs > 5_000L) player.seekTo(resumePositionMs)
        player.playWhenReady = !showResumePrompt
        player.prepare()""",
    "Autoplay control"
)

# Back button while resume dialog is visible
p = replace_once(
    p,
    """        when {
            showNextEpisodePrompt -> {""",
    """        when {
            showResumePrompt -> onBack()
            showNextEpisodePrompt -> {""",
    "Resume back handling"
)

# Completion callback
p = replace_once(
    p,
    """                if (
                    playbackState == Player.STATE_ENDED &&""",
    """                if (playbackState == Player.STATE_ENDED) {
                    playbackCompleted = true
                    onCompleted(item)
                }
                if (
                    playbackState == Player.STATE_ENDED &&""",
    "Playback completion"
)

# Don't overwrite cleared progress on disposal
p = replace_once(
    p,
    """            if (duration > 0L) {
                runCatching { onProgress(position, duration) }
            }""",
    """            if (duration > 0L && !playbackCompleted) {
                runCatching { onProgress(position, duration) }
            }""",
    "Dispose progress protection"
)

# More frequent automatic progress saving
p = replace_once(
    p,
    "            delay(10_000L)",
    "            delay(5_000L)",
    "Progress interval"
)

# Resume/start-over dialog
dialog = """
            if (showResumePrompt && !playbackCompleted) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xCC000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .widthIn(max = 440.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xF2161921)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                "أهلاً بعودتك!",
                                color = PlayerGold,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                item.title,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2
                            )
                            Text(
                                "آخر مشاهدة: ${formatTime(resumePositionMs)}",
                                color = Color(0xFFB8BBC3),
                                fontSize = 13.sp
                            )
                            Button(
                                onClick = {
                                    player.seekTo(resumePositionMs)
                                    showResumePrompt = false
                                    player.play()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PlayerGold,
                                    contentColor = Color(0xFF151922)
                                )
                            ) {
                                Text("استئناف المشاهدة")
                            }
                            OutlinedButton(
                                onClick = {
                                    onClearProgress(item)
                                    player.seekTo(0L)
                                    positionMs = 0L
                                    showResumePrompt = false
                                    player.play()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("ابدأ من البداية", color = Color.White)
                            }
                        }
                    }
                }
            }

"""

p = replace_once(
    p,
    "            if (showNextEpisodePrompt && nextEpisode != null) {",
    dialog + "            if (showNextEpisodePrompt && nextEpisode != null) {",
    "Resume dialog UI"
)

# GoldenApp callbacks
a = replace_once(
    a,
    """                onBack = viewModel::closePlayer,
                nextEpisode = nextEpisode,""",
    """                onBack = viewModel::closePlayer,
                onClearProgress = viewModel::clearProgress,
                onCompleted = viewModel::clearProgress,
                nextEpisode = nextEpisode,""",
    "GoldenApp callbacks"
)

# ViewModel clear progress method
marker = "    fun closePlayer() {"
clear_method = """    fun clearProgress(item: MediaItem) {
        val profileId = uiState.value.activeProfileId
        viewModelScope.launch {
            repository.removeHistory(item, profileId)
            val current = uiState.value
            if (current.activeProfileId == profileId) {
                val updated = current.history.filterNot {
                    it.item.id == item.id &&
                    it.item.kind == item.kind &&
                    it.item.sourceKey == item.sourceKey
                }
                uiState.value = current.copy(history = updated)
            }
        }
    }

"""
v = replace_once(v, marker, clear_method + marker, "ViewModel clear progress")

player.write_text(p)
app.write_text(a)
vm.write_text(v)

print("SUCCESS: Resume feature changes applied.")
print("Backup files created with .before-resume suffix.")
