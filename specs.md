# General
- A basic Android app that plays music.
- Use Spotify Android SDK.
- It plays songs from one playlist.

# Versioning
- Version is derived from 7 char git commit hash.

# UI
- Background is #161616
- Playback controls at the bottom, with #060606 background.
- Progress bar above buttons.
- Buttons order: setup, previous song, play/pause, next, repeat.
- Use icons on the buttons, not text.
- Above a tile for every song of the playlist.
- The currently playing song is highlighted with green text.
- The next song (see below) is highlighted with a yellow border around the song.

# Behavior

## Don't play immediately
- On click of a title, it only starts playing immediately if playback is currently paused.
- If a song is playing currently, it instead empties the queue and enqeues the song as the next
  song.

  Implementation notes (Spotify App Remote SDK limits):
  - The SDK can neither clear nor reorder the queue, and `queue()` only appends.
  - So the clicked song is held in the app as the "next" song (a second click replaces it)
    and enqueued 2 seconds before the current song ends (immediately if less than 2s remain).
  - Pausing postpones the enqueue until playback resumes.
  - The Spotify connection and the held song live in a foreground service (`PlaybackService`), so
    the enqueue also works with a locked screen. It stops itself when the app is closed and no
    next song is held/enqueued.
  - Songs already in Spotify's queue still play before it.

## Setup mode
- Click on the setup button opens a new setup view.
- Setup mode allows to toggle the "Don't play immediately" feature, but inversed ('Play immediately').
- Setup mode allows to configure the playlist(s).
- Multiple playlists can be added or removed.
- One playlist is the active one, which can be selected in the setup view.
- Input field accepts a spotify playlist URI (like 'spotify:playlist:75k8tKRybrT1rX7UH02i8V' or a share URL like 'https://open.spotify.com/playlist/00lb9VY0Y8UrnmnOKuviSR?si=482fa8ca8cd74ede').
- 'Back' button.
- Setup mode shows version.
