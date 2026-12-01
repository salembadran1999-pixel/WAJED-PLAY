GOLDEN IPTV - Premium category tiles patch

Apply this patch by extracting the ZIP into the ROOT of your existing GOLDEN_IPTV project.
It adds three WebP category tiles (Live TV, Movies/VOD, Series), updates HomeScreen.kt to show
three responsive, clickable category cards, and keeps the app locked to landscape orientation.

After extraction, from the project root run:
  git diff --check
  git add app/src/main/AndroidManifest.xml app/src/main/java/com/goldeniptv/player/ui/screens/HomeScreen.kt app/src/main/res/drawable-nodpi/
  git commit -m "Add premium landscape category tiles"
  git push

Then watch the Android APK workflow in GitHub Actions.
