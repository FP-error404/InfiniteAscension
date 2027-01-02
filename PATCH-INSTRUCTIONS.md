# Pending repository steps

After the first green build:

1. Commit the schema JSON that Room wrote to `core/data/schemas/` (also uploaded by CI as
   `infinite-ascension-room-schema`). The current version file is `7.json`.

The Gradle Wrapper is now committed. Keep `gradlew` executable
(`git update-index --chmod=+x gradlew` if your checkout lost the flag).

Build commands are in README.md.
