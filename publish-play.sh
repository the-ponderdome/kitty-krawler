#!/usr/bin/env bash
# Copies the built game (dist/) to the public repository <owner>/<name>-play,
# which GitHub Pages serves at https://<owner>.github.io/<name>-play/.
# Only the playable files go there; the source code stays in this private repository.
# Build first (mise exec -- mvn package), then run ./publish-play.sh.
set -euo pipefail
cd "$(dirname "$0")"

repo=the-ponderdome/kitty-krawler-play
work="${TMPDIR:-/tmp}/$(basename "$repo")"
source_commit=$(git rev-parse --short HEAD)

if [ -d "$work/.git" ]; then
  git -C "$work" pull -q --ff-only
else
  rm -rf "$work"
  gh repo clone "$repo" "$work" -- -q
fi

# Replace everything but the play repo's own README with the fresh build.
find "$work" -mindepth 1 -maxdepth 1 ! -name .git ! -name README.md -exec rm -rf {} +
cp -r dist/. "$work/"
touch "$work/.nojekyll"

git -C "$work" add -A
if git -C "$work" diff --cached --quiet; then
  echo "Public copy is already up to date."
else
  git -C "$work" commit -q -m "Game build from $(basename "$PWD") $source_commit"
  git -C "$work" push -q
  echo "Published build $source_commit: https://${repo%%/*}.github.io/${repo##*/}/"
fi
