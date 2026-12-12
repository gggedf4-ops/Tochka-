package app.tochka

import android.app.Application
import android.content.ContentUris
import android.media.MediaPlayer
import android.net.Uri
import android.provider.MediaStore.Audio.Media
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel

data class Track(val uri: Uri, val title: String, val artist: String, val length: Int)

class Player(app: Application) : AndroidViewModel(app) {
    var tracks by mutableStateOf(listOf<Track>())
    var index by mutableIntStateOf(-1)
    var playing by mutableStateOf(false)
    var position by mutableIntStateOf(0)
    var scrubbing = false
    private var ready = false
    private var media: MediaPlayer? = null
    val current get() = tracks.getOrNull(index)

    fun load() {
        val found = mutableListOf<Track>()
        getApplication<Application>().contentResolver.query(
            Media.EXTERNAL_CONTENT_URI,
            arrayOf(Media._ID, Media.TITLE, Media.ARTIST, Media.DURATION),
            "${Media.IS_MUSIC} != 0", null, "${Media.TITLE} ASC"
        )?.use { c ->
            while (c.moveToNext()) found += Track(
                ContentUris.withAppendedId(Media.EXTERNAL_CONTENT_URI, c.getLong(0)),
                c.getString(1) ?: "Без названия",
                c.getString(2)?.takeIf { it != "<unknown>" } ?: "Неизвестный исполнитель",
                c.getInt(3)
            )
        }
        tracks = found
    }

    fun play(i: Int) {
        if (tracks.isEmpty()) return
        index = i.mod(tracks.size)
        media?.release()
        ready = false; position = 0; playing = true
        media = MediaPlayer().apply {
            setDataSource(getApplication<Application>(), tracks[index].uri)
            setOnPreparedListener { ready = true; if (playing) start() }
            setOnCompletionListener { play(index + 1) }
            setOnErrorListener { _, _, _ -> playing = false; true }
            prepareAsync()
        }
    }

    fun toggle() {
        playing = !playing
        if (ready) if (playing) media?.start() else media?.pause()
    }

    fun seek(ms: Int) { position = ms; if (ready) media?.seekTo(ms) }
    fun tick() { if (ready && !scrubbing) position = media?.currentPosition ?: 0 }
    override fun onCleared() { media?.release() }
}
