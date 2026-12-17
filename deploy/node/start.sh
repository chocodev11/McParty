#!/bin/sh
# One McParty node. Keep every G1 flag: without InitiatingHeapOccupancyPercent and G1ReservePercent a busy node
# runs into full collections of almost a second. On Pterodactyl put the line into the startup command instead.
# Give the container HEAP + 2G for metaspace, threads and direct buffers; about 9G of heap holds 24 board parties.
# Compact object headers (JDK 25, JEP 519) take 4-8 bytes off every object.
exec java -Xms${HEAP:-7G} -Xmx${HEAP:-7G} -XX:+UseCompactObjectHeaders \
  -XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=200 -XX:+UnlockExperimentalVMOptions \
  -XX:+DisableExplicitGC -XX:+AlwaysPreTouch -XX:G1HeapWastePercent=5 -XX:G1MixedGCCountTarget=4 \
  -XX:InitiatingHeapOccupancyPercent=15 -XX:G1MixedGCLiveThresholdPercent=90 \
  -XX:G1RSetUpdatingPauseTimePercent=5 -XX:SurvivorRatio=32 -XX:+PerfDisableSharedMem \
  -XX:MaxTenuringThreshold=1 -Dusing.aikars.flags=https://mcflags.emc.gs -Daikars.new.flags=true \
  -XX:G1NewSizePercent=30 -XX:G1MaxNewSizePercent=40 -XX:G1HeapRegionSize=8M -XX:G1ReservePercent=20 \
  -jar server.jar --nogui
