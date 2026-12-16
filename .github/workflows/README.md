# Workflows

- `ci.yml` runs tests and builds the Android debug APK plus Linux and Windows desktop
  distributables on every push to `main` and every pull request.
- Builds are uploaded as workflow artifacts only. There is no automatic release or tag
  workflow; releases are created manually only when explicitly requested.
