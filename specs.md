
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

## Behavior
- On click of a title, it only starts playing immediately if playback is currently paused.
- If a song is playing currently, it instead empties the queue and enqeues the song as the next
  song.

