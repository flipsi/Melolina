
# General
- A basic Android app that plays music.
- Use Spotify Android SDK.
- It plays songs from one playlist, for now hardcoded to spotify:playlist:75k8tKRybrT1rX7UH02i8V

# UI
- Background is #161616
- Playback controls at the bottom, with #060606 background.
- Buttons order: shuffle, previous song, play/pause, next, repeat.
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
  - Songs already in Spotify's queue still play before it; the held song is dropped if the app is stopped.
