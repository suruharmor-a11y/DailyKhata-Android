# DailyKhata original logo asset

The repository does not currently contain the approved original DailyKhata PNG at
`app/src/main/res/drawable/dailykhata_logo.png`. The unrelated
`tez_infotech_logo.xml` must not be used as a substitute.

When the owner uploads the original, identity-approved PNG, add it at exactly:

`app/src/main/res/drawable/dailykhata_logo.png`

The MainActivity top bar already looks up the optional Android drawable resource
`dailykhata_logo` at runtime. It displays that exact asset when present; until
then it shows a neutral “DK” text fallback. The launcher currently uses a simple
ledger-shaped temporary fallback icon, not the original brand logo. The unrelated
TEZ logo has been removed from both the top bar and launcher resources.
Use the original image unchanged (no redraw, recolor, crop, or replacement).
