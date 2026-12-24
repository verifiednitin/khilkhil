package com.nitinindore99.balram.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitinindore99.balram.R
import com.nitinindore99.balram.renderer.LordRamRenderer
import com.nitinindore99.balram.stories.HindiStories
import com.nitinindore99.balram.stories.HindiStory
import com.nitinindore99.balram.stories.StoryArtCanvas
import com.nitinindore99.balram.stories.StoryNarrator

/**
 * Illustrated Hindi Story Library & Reader narrated by Ramji.
 * Supports jumping directly to a random kids story with auto-narration!
 */
@Composable
fun StoriesScreen(
    narrator: StoryNarrator,
    onBack: () -> Unit,
    onTalkAboutStory: (HindiStory) -> Unit,
    modifier: Modifier = Modifier,
    initialStoryId: String? = null,
    autoPlayOnOpen: Boolean = false,
) {
    var selectedStory by remember(initialStoryId) {
        mutableStateOf(initialStoryId?.let { HindiStories.findById(it) })
    }
    var pageIndex by remember(initialStoryId) { mutableIntStateOf(0) }

    val isSpeaking by narrator.isSpeaking.collectAsState()
    val cadenceEnergy by narrator.cadenceEnergy.collectAsState()

    DisposableEffect(Unit) {
        onDispose {
            narrator.stop()
        }
    }

    // Automatically read page aloud when opened via "Kahani Sunao!"
    LaunchedEffect(selectedStory?.id, pageIndex, autoPlayOnOpen) {
        val st = selectedStory
        if (st != null && autoPlayOnOpen) {
            val page = st.pages[pageIndex.coerceIn(0, st.pages.lastIndex)]
            val text = if (pageIndex == st.pages.lastIndex) {
                "${page.hindiText}। और बच्चों, इस कहानी की सीख है: ${st.moralHindi}"
            } else {
                page.hindiText
            }
            narrator.speak(text, playWarmChime = pageIndex == 0) {
                if (pageIndex < st.pages.lastIndex) {
                    pageIndex += 1
                }
            }
        }
    }

    var frameTimeMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis { ms -> frameTimeMs = ms }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFFF5DC),
                        Color(0xFFFFE8BA),
                        Color(0xFFFDE0A8),
                    ),
                ),
            ),
    ) {
        val currentStory = selectedStory
        if (currentStory == null) {
            StoryLibraryView(
                frameTimeMs = frameTimeMs,
                onBack = {
                    narrator.stop()
                    onBack()
                },
                onRandomStory = {
                    val randomPick = HindiStories.pickRandom()
                    narrator.stop()
                    selectedStory = randomPick
                    pageIndex = 0
                    val text = randomPick.pages.first().hindiText
                    narrator.speak(text, playWarmChime = true) {
                        if (randomPick.pages.size > 1) pageIndex = 1
                    }
                },
                onSelectStory = { story ->
                    narrator.stop()
                    selectedStory = story
                    pageIndex = 0
                },
            )
        } else {
            StoryReaderView(
                story = currentStory,
                pageIndex = pageIndex,
                frameTimeMs = frameTimeMs,
                isSpeaking = isSpeaking,
                cadenceEnergy = cadenceEnergy,
                onBackToLibrary = {
                    narrator.stop()
                    selectedStory = null
                },
                onNextRandomStory = {
                    val nextPick = HindiStories.pickRandom(excludeId = currentStory.id)
                    narrator.stop()
                    selectedStory = nextPick
                    pageIndex = 0
                    narrator.speak(nextPick.pages.first().hindiText, playWarmChime = true) {
                        if (nextPick.pages.size > 1) pageIndex = 1
                    }
                },
                onPageChange = { newIndex ->
                    narrator.stop()
                    pageIndex = newIndex.coerceIn(0, currentStory.pages.lastIndex)
                },
                onToggleSpeak = { textToSpeak ->
                    if (isSpeaking) {
                        narrator.stop()
                    } else {
                        narrator.speak(textToSpeak, playWarmChime = pageIndex == 0)
                    }
                },
                onTalkAboutStory = {
                    narrator.stop()
                    onTalkAboutStory(currentStory)
                },
            )
        }
    }
}

@Composable
private fun StoryLibraryView(
    frameTimeMs: Long,
    onBack: () -> Unit,
    onRandomStory: () -> Unit,
    onSelectStory: (HindiStory) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(44.dp)
                    .background(Color(0xFFFFFBF0), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = Color(0xFF5D2906),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.stories_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF4A2105),
                )
                Text(
                    text = stringResource(R.string.stories_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF7D481B),
                )
            }
        }

        // Playful Ramji storyteller card + 1-tap Random Story button
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFDF9B)),
            border = BorderStroke(1.5.dp, Color(0xFFE7AD43)),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        modifier = Modifier.size(64.dp),
                        shape = CircleShape,
                        color = Color(0xFFFFF5DC),
                        border = BorderStroke(2.dp, Color(0xFFD97706)),
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            LordRamRenderer.draw(
                                canvas = drawContext.canvas.nativeCanvas,
                                width = size.width,
                                height = size.height,
                                timeMs = frameTimeMs,
                                voiceEnergy = 0f,
                                mood = LordRamRenderer.Mood.BLESSING,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "रामजी की मज़ेदार कहानियाँ",
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4A2105),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "बटन दबाओ या बोलो “कहानी सुनाओ” — रामजी प्यारी आवाज़ में सुनाएंगे!",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF6B3A10),
                            lineHeight = 18.sp,
                        )
                    }
                }
                Button(
                    onClick = onRandomStory,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD97706),
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Casino,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.mode_stories),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(HindiStories.all, key = { it.id }) { story ->
                val coverPage = story.pages.first()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { onSelectStory(story) },
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFDF7)),
                    border = BorderStroke(1.2.dp, Color(0xFFE9C77B)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StoryArtCanvas(
                            scene = coverPage.scene,
                            topColor = coverPage.bgTopColor,
                            bottomColor = coverPage.bgBottomColor,
                            accentColor = coverPage.accentColor,
                            modifier = Modifier
                                .size(84.dp)
                                .clip(RoundedCornerShape(18.dp)),
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xFFFFECC2),
                                ) {
                                    Text(
                                        text = story.badgeHindi,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF9A3412),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xFFF3E8FF),
                                ) {
                                    Text(
                                        text = story.ageTag,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF6B21A8),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = story.titleHindi,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF421C04),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = story.subtitleHindi,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF7B4B22),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(18.dp)) }
        }
    }
}

@Composable
private fun StoryReaderView(
    story: HindiStory,
    pageIndex: Int,
    frameTimeMs: Long,
    isSpeaking: Boolean,
    cadenceEnergy: Float,
    onBackToLibrary: () -> Unit,
    onNextRandomStory: () -> Unit,
    onPageChange: (Int) -> Unit,
    onToggleSpeak: (String) -> Unit,
    onTalkAboutStory: () -> Unit,
) {
    val page = story.pages[pageIndex.coerceIn(0, story.pages.lastIndex)]
    val isLastPage = pageIndex == story.pages.lastIndex
    val spokenContent = if (isLastPage) {
        "${page.hindiText}। और बच्चों, इस कहानी की सीख है: ${story.moralHindi}"
    } else {
        page.hindiText
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBackToLibrary,
                modifier = Modifier
                    .size(42.dp)
                    .background(Color(0xFFFFFBF0), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = Color(0xFF5D2906),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = story.titleHindi,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF421C04),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFFFFDC91),
            ) {
                Text(
                    text = stringResource(
                        R.string.story_page_indicator,
                        pageIndex + 1,
                        story.pages.size,
                    ),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF5D2906),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(26.dp)),
        ) {
            StoryArtCanvas(
                scene = page.scene,
                topColor = page.bgTopColor,
                bottomColor = page.bgBottomColor,
                accentColor = page.accentColor,
                modifier = Modifier.fillMaxSize(),
            )

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .size(72.dp),
                shape = CircleShape,
                color = Color(0xFFFFF6DE).copy(alpha = 0.94f),
                border = BorderStroke(2.dp, Color(0xFFFFCA28)),
                shadowElevation = 4.dp,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    LordRamRenderer.draw(
                        canvas = drawContext.canvas.nativeCanvas,
                        width = size.width,
                        height = size.height,
                        timeMs = frameTimeMs,
                        voiceEnergy = if (isSpeaking) cadenceEnergy else 0f,
                        mood = if (isSpeaking) {
                            LordRamRenderer.Mood.SPEAKING
                        } else {
                            LordRamRenderer.Mood.IDLE
                        },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFDF7)),
            border = BorderStroke(1.5.dp, Color(0xFFE7C77C)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = page.hindiText,
                    fontSize = 19.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF3E200B),
                )

                if (isLastPage) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFFFF1CC),
                        border = BorderStroke(1.dp, Color(0xFFE4B44E)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color(0xFFC2410C),
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.story_moral_label),
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF9A3412),
                                    fontSize = 14.sp,
                                )
                            }
                            Text(
                                text = story.moralHindi,
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                color = Color(0xFF4A2511),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = { onPageChange(pageIndex - 1) },
                enabled = pageIndex > 0,
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.btn_prev_page), fontSize = 13.sp)
            }

            Button(
                onClick = { onToggleSpeak(spokenContent) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSpeaking) Color(0xFFC2410C) else Color(0xFFD97706),
                    contentColor = Color.White,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            ) {
                Icon(
                    imageVector = if (isSpeaking) Icons.Rounded.Pause else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        if (isSpeaking) R.string.btn_pause_reading else R.string.btn_read_aloud,
                    ),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }

            OutlinedButton(
                onClick = { onPageChange(pageIndex + 1) },
                enabled = pageIndex < story.pages.lastIndex,
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(stringResource(R.string.btn_next_page), fontSize = 13.sp)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = onNextRandomStory,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = Color(0xFFFFECB3),
                    contentColor = Color(0xFF4A2105),
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Casino,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.btn_random_story),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 13.sp,
                )
            }

            FilledTonalButton(
                onClick = onTalkAboutStory,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = Color(0xFFFFE09A),
                    contentColor = Color(0xFF4A2105),
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.btn_discuss_with_ram),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 13.sp,
                )
            }
        }
    }
}
