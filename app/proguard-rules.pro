# ProGuard rules for DigmaWatchApp
-keepattributes *Annotation*

# Keep protocol event/packet names readable in BLE diagnostics logs
-keep class com.digma.watchapp.protocol.DigmaProtocolCodec$IncomingPacket { *; }
-keep class com.digma.watchapp.protocol.DigmaProtocolCodec$IncomingPacket$* { *; }
-keep class com.digma.watchapp.protocol.DigmaProtocolCodec$WatchAction { *; }
-keep class com.digma.watchapp.protocol.DigmaProtocolCodec$NotificationType { *; }
-keep class com.digma.watchapp.protocol.SxrKeepFitCodec$SxrEvent { *; }
-keep class com.digma.watchapp.protocol.SxrKeepFitCodec$SxrEvent$* { *; }
