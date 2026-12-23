# Live TV (Android) — GitHub par zero cost

## Links kaise badlein (Admin panel = channels.json)
1. Repo mein `channels.json` kholen → pencil (Edit) dabayein.
2. Link badlein / naya item add karein → **Commit changes**.
3. Jo users ki app khuli hai unke paas 30 sec – 2 min mein update aa jayega.

Har item ke fields:

| Field | Zaroori? | Matlab |
|---|---|---|
| `id` | haan | Har item ka alag number |
| `title` | haan | Naam |
| `category` | haan | Tab ka naam (Live, Movies, Sports...) |
| `url` | haan | Stream link (.m3u8, .mpd, .mp4) |
| `poster` | nahi | Tasveer ka link |
| `enabled` | nahi | `false` likhein to item chhup jayega |
| `user_agent` | nahi | Kuch IPTV links ke liye |
| `referer` | nahi | Kuch IPTV links ke liye |

`notice` mein likhi line app ke upar laal patti mein dikhti hai (khali chhorein to nahi dikhegi).

**Dhyan:** Har item ke baad comma `,` lagta hai, aakhri item ke baad nahi. JSON ghalat hui to app purana data dikhati rahegi aur upar error likh degi.

## APK kahan milegi
Repo → **Releases** → latest → `LiveTV.apk`.
Code mein koi bhi tabdeeli commit karein to GitHub Actions khud nayi APK bana deta hai, aur purani app users ko "Naya version" ka message dikhati hai.

## App ka naam badalna
`app/src/main/res/values/strings.xml` → `app_name`.
