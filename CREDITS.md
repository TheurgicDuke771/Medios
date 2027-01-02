# Credits

Thank you to everyone whose work helps Medios. This list grows with the app: each change that learns
from another project, or uses something new, adds it here.

## Projects we learned from

We read parts of these to see how others solved the same problems. Medios uses ideas from them, but
no code was copied.

| Project | Licence | What we looked at |
|---|---|---|
| [K56](https://github.com/HochleistungsChilla/K56) | GPL-3.0 | Playing songs from Emby and Jellyfin, signing in to Plex |
| [Yuzic](https://github.com/yuzicapp/yuzic) | GPL-3.0 | Talking to Emby and Jellyfin, and how the two differ |
| [Moonfin](https://github.com/Moonfin-Client/Moonfin-Core) | GPL-3.0 | Finding servers, incomplete addresses, keeping the sign-in safe |
| [Metrolist](https://github.com/MetrolistGroup/Metrolist) | GPL-3.0 | How YouTube Music works, with and without an account |

We also looked at what these can do while planning Medios:
[Echo](https://github.com/brahmkshatriya/echo) (GPL-3.0),
[Finamp](https://github.com/finamp-app/finamp) (MPL-2.0) and
[Linthra](https://github.com/TheZupZup/Linthra) (AGPL-3.0).

## Android and libraries

The full list and the licence texts are in [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).

- [Android Open Source Project](https://source.android.com) (AOSP): Android itself, and its
  [AndroidX](https://github.com/androidx/androidx) libraries, with
  [Media3](https://github.com/androidx/media) for playing music (Apache 2.0)
- [Material Components for Android](https://github.com/material-components/material-components-android)
  (Apache 2.0)
- [Glide](https://github.com/bumptech/glide) for covers (BSD, MIT and Apache 2.0)

## Artwork

- **Album cover on the first intro slide** (`app/src/main/res/drawable-nodpi/intro_album.webp`):
  *Dirty Wings* (2007) by [Josh Woodward](https://www.joshwoodward.com/), licensed under
  [CC BY 3.0 US](https://creativecommons.org/licenses/by/3.0/us/).
  Taken from the [artist's website](https://www.joshwoodward.com/album/DirtyWings); the licence is recorded on
  [Wikimedia Commons](https://commons.wikimedia.org/wiki/File:Josh_Wooward_-_Dirty_Wings.png).
  Changes: resized, corners rounded, and a drawn vinyl record and shadow added behind it.
- **Cover of songs without one** (`defaultalbumart.jpg` in `app/src/main/res/`):
  designed by [Freepik](https://www.freepik.com), now called Magnific.
- **Play, shuffle, repeat and skip icons** (`ic_play.xml`, `ic_shuffle.xml`, `ic_repeat.xml`,
  `ic_repeat_one.xml`, `ic_replay_10.xml` and `ic_forward_10.xml` in `app/src/main/res/drawable/`):
  [Material Icons](https://github.com/google/material-design-icons) by Google (Apache 2.0).
