# pusher-java-client parses its protocol messages with Gson reflection.
-keep class com.pusher.client.** { *; }
-keep class org.java_websocket.** { *; }
-dontwarn org.slf4j.**
-dontwarn javax.annotation.**