# General
- A basic Android app that plays music.
- Use Spotify Android SDK.
- It plays songs from one playlist.

# Versioning
- Version is derived from 7 char git commit hash.

# UI
- Background is #161616
- On startup, the app icon is shown centered on the dark background while the app is loading
  (until the playlist has loaded), then fades out.
- Playback controls at the bottom, with #060606 background.
- Progress bar above buttons.
- The app is full screen (status and navigation bars hidden; a swipe from the edge reveals them
  temporarily). This applies to the main and the settings view.
- Hiding the buttons behind the slider is an option ('Hide controls behind slider' in settings, on by
  default). If it is disabled, there is no slider and the buttons are shown immediately and always;
  the rules below then don't apply (including authentication).
- The buttons are hidden behind a slide-to-unlock control (custom view `SlideToUnlockView`). The
  progress bar stays visible, and the control has the same height as the button row.
  - The slide path is a visible, subtle gray pill; the thumb is a big circle with a chevron.
  - It can only be operated by grabbing the thumb and dragging it; tapping elsewhere on the path
    does nothing (it is not a seek bar).
  - Dragging the thumb all the way from left to right (release at >= 95%) replaces it with the
    buttons. Releasing earlier snaps it back to the left.
  - If 'Require authentication' is enabled in settings, the buttons only appear after a successful
    biometric authentication (device PIN as fallback) following the slide; if it fails or is
    cancelled, the slider snaps back. Needs Android 9+; on older versions there is no prompt.
  - The slider is shown again (buttons hidden) whenever the app returns to the foreground: after
    switching apps, after locking/unlocking the screen, and after returning from settings mode.
  - Touching the song grid (tap or scroll) also hides the buttons behind the slider again.
- Buttons order: settings, previous song, play/pause, next, repeat.
- Use icons on the buttons, not text.
- Settings and repeat buttons are gray (repeat turns green when active). Play/pause is bigger than the
  others, a white circle with a black icon, like in the Spotify app.
- Rounded corners everywhere: song tiles (cover and highlight border), and in settings mode the
  cards, buttons, input field and playlist rows.
- Above a tile for every song of the playlist (3 per row by default, configurable in settings).
- Songs of the same album would have identical covers. Every song whose cover is used by more
  than one song of the playlist (the first one included) gets its own zoomed crop (cycling through
  the four quadrants) and an emoji badge in the bottom right corner, so each tile looks unique.
  Songs with a cover of their own stay plain. Badges are unique across the whole playlist, even
  between different albums (64 emojis; beyond that the badge background color changes).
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

## Settings mode
- Click on the settings button opens a new settings view.
- Settings mode allows to toggle 'Full screen' (on by default; hides the status and navigation bars in
  all views) and 'Keep screen on' (off by default; prevents the screen from turning off while the
  app is open).
- Settings mode allows to toggle the "Don't play immediately" feature, but inversed ('Play immediately').
- Settings mode is spacious and uses larger text and controls: settings and playlists are grouped in
  rounded cards.
- Settings mode allows to toggle 'Hide controls behind slider' (on by default), see the UI section.
  It is listed above the authentication option.
- Settings mode allows to toggle 'Require authentication' (off by default), see the slider above. The
  option is only shown while 'Hide controls behind slider' is enabled and hidden otherwise (it
  appears/disappears immediately when the slider option is toggled).
- Settings mode allows to configure the number of tiles per row in the grid (1-6, default 3).
- Settings mode allows to configure the playlist(s).
- Multiple playlists can be added or removed. Every playlist has a delete button (trash icon),
  also when it is the only one. The playlist title is shown in bold, the URI below it. Deleting the
  last playlist leaves settings and shows the welcome screen again.
- One playlist is the active one, which can be selected in the settings view.
- Input field accepts a spotify playlist URI (like 'spotify:playlist:75k8tKRybrT1rX7UH02i8V' or a share URL like 'https://open.spotify.com/playlist/00lb9VY0Y8UrnmnOKuviSR?si=482fa8ca8cd74ede').
- Back icon button (arrow), fixed at the bottom left (the playlist list scrolls above it).
- Settings mode shows a footer: "Melolina. Made by Flipsi." on the left and the version on the right.

## Welcome screen
- There is no default playlist. As long as no playlist is configured (first start, or after the last
  one was deleted), a welcome screen is shown instead of the main view; it doesn't appear as long as a playlist exists.
- It shows the app icon, "Welcome to Melolina", a short tagline and a card "Add your first playlist"
  with the playlist input field (same URI / share URL formats as in settings mode), a 'Get started'
  button and a short hint how to copy a playlist link in Spotify.
- An invalid input shows an error and stays on the welcome screen. A valid playlist is added and
  made the active one, then the main view opens.
- Back leaves the app (there is nothing to go back to without a playlist).

## Code structure
Source is in `app/src/main/java/com/melolina/app`; the three screens (`MainActivity`,
`SettingsActivity`, `WelcomeActivity`) stay in the root package and only wire things together.
- `data/`: persisted state, no UI. `Settings` (toggles, tiles per row), `Playlists` (list, active
  playlist, URI parsing), `PlaylistNames` (online lookup + cache). All use the one `Prefs` file.
- `playback/`: `PlaybackService` (foreground service owning the Spotify connection),
  `NextSongQueue` (the hold-and-enqueue-before-the-end logic) and `PlaybackNotification`.
- `covers/`: `CoverVariants` (pure logic: which tiles share a cover and get which variant) and
  `CoverBadge` (draws the crop and emoji badge).
- `ui/`: reusable views and helpers: `TileAdapter`, `SlideToUnlockView`, `SquareImageView`,
  `LoadingOverlay`, `BiometricUnlock`, `DisplaySettings`, and the shared look of the settings/welcome
  screens (`Views.kt` helpers, `Theme.kt` dimensions).
- All user-visible text lives in `res/values/strings.xml` (activities and views use
  `getString(R.string.…)`, the layout references `@string/…`).
- Colors live only in `res/values/colors.xml` (used by layouts, drawables and Kotlin via
  `Context.color(R.color.…)`); sizes shared by several views are in `ui/Dimens`.
