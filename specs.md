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
- The app is full screen (status and navigation bars hidden; a swipe from the edge reveals them
  temporarily). This applies to the main and the setup view.
- Hiding the buttons behind the slider is an option ('Hide controls behind slider' in setup, on by
  default). If it is disabled, there is no slider and the buttons are shown immediately and always;
  the rules below then don't apply (including authentication).
- The buttons are hidden behind a slide-to-unlock control (custom view `SlideToUnlockView`). The
  progress bar stays visible, and the control has the same height as the button row.
  - The slide path is a visible, subtle gray pill; the thumb is a big circle with a chevron.
  - It can only be operated by grabbing the thumb and dragging it; tapping elsewhere on the path
    does nothing (it is not a seek bar).
  - Dragging the thumb all the way from left to right (release at >= 95%) replaces it with the
    buttons. Releasing earlier snaps it back to the left.
  - If 'Require authentication' is enabled in setup, the buttons only appear after a successful
    biometric authentication (device PIN as fallback) following the slide; if it fails or is
    cancelled, the slider snaps back. Needs Android 9+; on older versions there is no prompt.
  - The slider is shown again (buttons hidden) whenever the app returns to the foreground: after
    switching apps, after locking/unlocking the screen, and after returning from setup mode.
  - Touching the song grid (tap or scroll) also hides the buttons behind the slider again.
- Buttons order: setup, previous song, play/pause, next, repeat.
- Use icons on the buttons, not text.
- Setup and repeat buttons are gray (repeat turns green when active). Play/pause is bigger than the
  others, a white circle with a black icon, like in the Spotify app.
- Rounded corners everywhere: song tiles (cover and highlight border), and in setup mode the
  cards, buttons, input field and playlist rows.
- Above a tile for every song of the playlist (3 per row by default, configurable in setup).
- The currently playing song is highlighted with green text.
- The next song (see below) is highlighted with a yellow border around the song.

# Behavior

## Background operation
- The Spotify connection and the held "next" song live in a foreground service (`PlaybackService`,
  with a notification), so enqueueing works with a locked screen or while another app is shown.
- The service stops itself when the app is closed and no next song is held or enqueued.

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
- Setup mode is spacious and uses larger text and controls: settings and playlists are grouped in
  rounded cards.
- Setup mode allows to toggle 'Hide controls behind slider' (on by default), see the UI section.
  It is listed above the authentication option.
- Setup mode allows to toggle 'Require authentication' (off by default), see the slider above. It
  only has an effect if the controls are hidden behind the slider.
- Setup mode allows to configure the number of tiles per row in the grid (1-6, default 3).
- Setup mode allows to configure the playlist(s).
- Multiple playlists can be added or removed.
- One playlist is the active one, which can be selected in the setup view.
- Input field accepts a spotify playlist URI (like 'spotify:playlist:75k8tKRybrT1rX7UH02i8V' or a share URL like 'https://open.spotify.com/playlist/00lb9VY0Y8UrnmnOKuviSR?si=482fa8ca8cd74ede').
- 'Back' button, fixed at the bottom left (the playlist list scrolls above it).
- Setup mode shows version.
