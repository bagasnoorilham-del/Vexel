package com.vexel.studio.ui.about

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vexel.studio.BuildConfig
import com.vexel.studio.ui.components.VexelLogo
import com.vexel.studio.ui.theme.VexelColors

@Composable
fun AboutScreen(
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VexelColors.MainBackground)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = VexelColors.PrimaryText
                )
            }
            Text(
                text = "About",
                style = MaterialTheme.typography.titleLarge
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Surface(
            color = VexelColors.SurfaceCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, VexelColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                VexelLogo(size = 72.dp)
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "VEXEL Video Editor",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Created & Developed by Duyzz Developer",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VexelColors.Accent,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            color = VexelColors.SurfaceCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, VexelColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(20.dp)
            ) {
                Text(
                    text = "Overview",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "VEXEL is a minimalist native Android video editor built for fast, beat-synchronized visual edits. Import a clip or photo, load music, mark or auto-detect beats, apply one-tap OpenGL ES 2.0 motion effects, and export crisp MP4 video.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VexelColors.SecondaryText,
                    lineHeight = 20.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            color = VexelColors.SurfaceCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, VexelColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(20.dp)
            ) {
                Text(
                    text = "Technology Stack",
                    style = MaterialTheme.typography.titleMedium
                )
                TechRow("Language", "Kotlin & Coroutines")
                TechRow("UI Framework", "Jetpack Compose (Material 3)")
                TechRow("Graphics Engine", "OpenGL ES 2.0 + GLSL Shaders")
                TechRow("Media Pipeline", "MediaCodec, MediaExtractor, MediaMuxer")
                TechRow("Audio Analysis", "PCM RMS Energy & Adaptive Beat Detection")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Copyright © 2026 VEXEL. All rights reserved.",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

@Composable
private fun TechRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = VexelColors.SecondaryText
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = VexelColors.PrimaryText
        )
    }
}
