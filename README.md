# pong-pwa

An offline-first Pong PWA written in Scala.js and built with sbt.

## Prerequisites

- OpenJDK 26.0.1 at `/opt/homebrew/Cellar/openjdk/26.0.1`
- `direnv`
- `sbt`

Allow the project environment once:

```sh
direnv allow
```

## Development

Build the static app into `dist/`:

```sh
sbt dist
```

Serve the result locally:

```sh
cd dist
python3 -m http.server 8000
```

Open `http://localhost:8000`.

## GitHub Pages

This repo includes a GitHub Actions workflow at `.github/workflows/pages.yml`.

After pushing the project to GitHub:

1. Open the repository on GitHub.
2. Go to Settings -> Pages.
3. Under Build and deployment, set Source to GitHub Actions.
4. Push to `main`, or run the Deploy GitHub Pages workflow manually.

The workflow builds the app with `sbt dist` and publishes the generated `dist/` folder. The app uses relative paths, so it can live under a project path such as `https://user.github.io/pong-pwa/`.

## Notes

- `public/service-worker.js` pre-caches the app shell, generated JavaScript, manifest, icon, and JSON config.
- Increment `CACHE_NAME` in `public/service-worker.js` when you want installed tablets to pick up a new cached version.
- The game currently uses canvas rendering and two-player pointer/keyboard input.
