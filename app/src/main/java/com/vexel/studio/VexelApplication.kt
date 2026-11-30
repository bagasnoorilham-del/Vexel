package com.vexel.studio

import android.app.Application
import com.vexel.studio.audio.AudioAnalyzer
import com.vexel.studio.data.repository.ProjectRepository
import com.vexel.studio.media.MediaMetadataHelper
import com.vexel.studio.media.exporter.VexelVideoExporter

class VexelApplication : Application() {

    val projectRepository: ProjectRepository by lazy { ProjectRepository(this) }
    val mediaMetadataHelper: MediaMetadataHelper by lazy { MediaMetadataHelper(this) }
    val audioAnalyzer: AudioAnalyzer by lazy { AudioAnalyzer(this) }
    val videoExporter: VexelVideoExporter by lazy { VexelVideoExporter(this) }
}
