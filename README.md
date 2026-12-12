# lvl_CustomItems

[Download the latest stable JAR](https://github.com/lvlahti/lvl_CustomItems/releases/latest/download/lvl_CustomItems.jar)

Install on Paper or Purpur 26.3 with Java 25. Stop the server, place one copy of lvl_CustomItems.jar in plugins/ alongside Minecraft Finder Bridge 1.20.0, then start the server. Use Minecraft Theme 1.26.1 Preview 19 to open Players > Give Item. Back up plugins/lvl_CustomItems/items.key privately along with your world. Existing signed items depend on that key.

## Release policy

For every plugin update, bump the version in pom.xml, run Maven package with tests on Java 25 and verify plugin.yml in the JAR. Publish the matching vX.Y.Z tag and lvl_CustomItems.jar as a regular Latest GitHub release here, with SHA-256 and compatibility notes. Verify the public download. Use a prerelease only when explicitly requested. Keep the JAR out of the Finder bundle.
