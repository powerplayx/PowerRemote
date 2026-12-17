# PowerRemote ships without reflective models. Keep the protobuf-free protocol
# and coroutine internals intact if aggressive shrinking is enabled later.
-dontwarn org.jetbrains.annotations.**
# The framework invokes these overrides through HID profile handles.
-keep class com.powerremote.app.bt.** { *; }
