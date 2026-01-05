package com.example.final_term_project

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Space
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.final_term_project.ui.theme.Final_term_projectTheme

class MainActivity : ComponentActivity() {

    private var mediaController by mutableStateOf<MediaController?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {

        val token = SessionToken(
            this,
            ComponentName(this, AudioService::class.java)
        )

        val controllerFuture = MediaController.Builder(this, token).buildAsync()

        controllerFuture.addListener(
            {
                val controller = controllerFuture.get()
                mediaController = controller
            },
            ContextCompat.getMainExecutor(this)
        )

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Final_term_projectTheme {
                if (mediaController != null) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        GrantPermission(mediaController!!)
                    }
                }
            }
        }
    }
}

/*
* This function is responsible for managing the user's permissions.
* Depending of the response of the permission, it will display the appropriate screen.
*/
@Composable
fun GrantPermission(controller: MediaController) {
    val context = LocalContext.current

    val permission = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            Manifest.permission.READ_MEDIA_AUDIO
        }
        else -> {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        )
    }

    val launcher = rememberLauncherForActivityResult(contract = ActivityResultContracts.RequestPermission()) {
        isGranted -> hasPermission = isGranted
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        if (hasPermission) {

            val songs = remember {
                mutableStateListOf<AudioFile>()
            }

            LaunchedEffect(Unit) {
                songs.clear()
                songs.addAll(loadAudioFiles(context))
            }

            MusicPlayer(songs, controller)

        } else {
            Column {
                Button(
                    onClick = {launcher.launch(permission)}
                ) {
                    Text("Grant permission to gain access to audio and media files")
                }
                Text("If you clicked \"Don\'t Allow\" and want to allow permission then go to settings to do so")
            }
        }
    }
}

// This is the data class for what an Audio File looks like
data class AudioFile(
    val id: Long,
    val title: String,
    val artist: String,
    val duration: Long,
    val uri: Uri
)

/*
This function is responsible for collecting the user's audio files if they granted permissions
and returning those audio files as a list.
 */
@SuppressLint("Recycle")
fun loadAudioFiles(context: Context): List<AudioFile> {

    val songs = mutableListOf<AudioFile>()

    val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

    val projection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.DURATION
    )

    val cursor = context.contentResolver.query(
        collection,
        projection,
        null,
        null,
        "${MediaStore.Audio.Media.TITLE} ASC"
    )

    if (cursor != null) {

        val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)

        while (cursor.moveToNext()) {
            val id = cursor.getLong(idColumn)
            val title = cursor.getString(titleColumn)
            val artist = cursor.getString(artistColumn)
            val duration = cursor.getLong(durationColumn)

            val uri = ContentUris.withAppendedId(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                id
            )

            songs.add(AudioFile(id, title, artist, duration, uri))
        }
    }
    return songs
}

/*
This function is responsible for displaying the users list of audio files.
This function also holds a call back
 */
@Composable
fun DisplaySongsList(
    songs : List<AudioFile>,
    selectedSong : AudioFile?,
    onSongClick: (AudioFile) -> Unit
) {
    LazyColumn (
        contentPadding = PaddingValues(bottom = 30.dp, top = 10.dp)
    ) {
        items(songs) {song ->

            val isSelected = song == selectedSong
            val background = if (isSelected) Color.DarkGray else Color.Transparent

            Row(modifier = Modifier
                .fillMaxWidth()
                .background(background)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .clickable { onSongClick(song) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.music_note_white),
                    contentDescription = "Music Note",
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(song.title, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(2.dp))
                    Text(song.artist)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicPlayer(songs: List<AudioFile>, controller: MediaController) {

    var selectedSong by remember { mutableStateOf<AudioFile?>(null) }

    var isExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {

        Text(
            text = "MP3 Player",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 30.dp, bottom = 10.dp)
                .wrapContentWidth(Alignment.CenterHorizontally)
        )

        Box(modifier = Modifier.weight(1f)) {
            DisplaySongsList(
                songs = songs,
                selectedSong = selectedSong,
                onSongClick = { clickedSong ->
                    selectedSong = clickedSong

                    val mediaItems = songs.map { song ->
                        val metadata = MediaMetadata.Builder()
                            .setTitle(song.title)
                            .setArtist(song.artist)
                            .build()

                        MediaItem.Builder()
                            .setUri(song.uri)
                            .setMediaMetadata(metadata)
                            .build()
                    }

                    controller.setMediaItems(mediaItems)
                    val clickedIndex = songs.indexOf(clickedSong)
                    controller.seekTo(clickedIndex, 0)
                    controller.prepare()
                    controller.play()
                }
            )
        }

        PlayBar(
            controller = controller,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clickable { isExpanded = true }
        )
        if (isExpanded) {
            ModalBottomSheet(
                onDismissRequest = { isExpanded = false }
            ) {
                FullScreenPlayer(
                    controller = controller
                )
            }
        }

    }
}

@Composable
fun PlayBar(controller: MediaController, modifier: Modifier = Modifier) {

    var currentSong by remember { mutableStateOf<MediaItem?>(null) }

    controller.addListener( object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentSong = mediaItem
            }
        }
    )

    if (currentSong != null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(100.dp)
                .background(Color.Gray)
        ) {
            Row(modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.graphic_eq),
                    contentDescription = "Music Note",
                    modifier = Modifier.size(50.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text("${currentSong!!.mediaMetadata.title}")
                }
            }
        }
    } else {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(100.dp)
                .background(Color.Gray)
        ) {
            Row(modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.graphic_eq),
                    contentDescription = "Music Note",
                    modifier = Modifier.size(50.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text("No song being currently played")
                }
            }
        }
    }
}

@Composable
fun FullScreenPlayer(
    controller: MediaController
) {

    var currentSong by remember { mutableStateOf<MediaItem?>(controller.currentMediaItem) }
    var isPlaying by remember { mutableStateOf(controller.isPlaying) }

    DisposableEffect(controller) {
        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentSong = mediaItem
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }

        controller.addListener(listener)

        onDispose {
            controller.removeListener(listener)
        }
    }

    val title = currentSong?.mediaMetadata?.title ?: "Unknown"
    val artist = currentSong?.mediaMetadata?.artist ?: "Unknown"
    val playPauseIcon = if (isPlaying) R.drawable.pause else R.drawable.play_arrow


    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Image(
            painter = painterResource(id = R.drawable.music_note_white),
            contentDescription = "Album Art",
            modifier = Modifier
                .size(120.dp)
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = "$title",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "$artist",
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(Modifier.height(30.dp))

        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { controller.seekToPrevious() }) {
                Image(
                    painter = painterResource(id = R.drawable.skip_previous),
                    contentDescription = "Previous",
                    modifier = Modifier.size(48.dp)
                )
            }
            IconButton(onClick = {
                if (controller.isPlaying) controller.pause() else controller.play()
            }) {
                Image(
                    painter = painterResource(
                        id = playPauseIcon
                    ),
                    contentDescription = "Play/Pause",
                    modifier = Modifier.size(64.dp)
                )
            }
            IconButton(onClick = { controller.seekToNext() }) {
                Image(
                    painter = painterResource(id = R.drawable.skip_next),
                    contentDescription = "Next",
                    modifier = Modifier.size(48.dp)
                )
            }
        }
    }
}

