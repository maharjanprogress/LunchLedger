# Branding images

Sources for the raster images in `public/`. Edit the source, then re-render from this folder with Chrome:

```bash
C="google-chrome --headless=new --hide-scrollbars"
$C --window-size=1200,630 --screenshot=../public/og-image.png og-image.html             # link-preview card
$C --window-size=180,180 --screenshot=../public/apple-touch-icon.png icon-square.svg      # iOS home screen (iOS rounds the corners)
$C --default-background-color=00000000 --window-size=192,192 --screenshot=../public/icon-192.png ../public/favicon.svg
$C --default-background-color=00000000 --window-size=512,512 --screenshot=../public/icon-512.png ../public/favicon.svg
```

- `og-image.html` is the 1200×630 card shared links show (WhatsApp, Viber, Messenger, Slack, X). It uses the self-hosted Mukta fonts from `public/fonts` and prints the site address, so re-render it if the domain changes.
- `icon-square.svg` is `public/favicon.svg` without the rounded corners.
- Social apps cache preview images, sometimes for days. To refresh a card after changing it, rename the file and update `og:image` in `src/index.html`.
