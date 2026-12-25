-dontwarn javax.lang.model.element.Modifier

-keep class com.samiiino.gallery.GalleryApplication {
    public *;
}
-keep class com.samiiino.gallery.MainActivity {
    public *;
}
-keep class com.samiiino.gallery.domain.diagnostics.DiagnosticId { public *; }
-keep class com.samiiino.gallery.domain.diagnostics.DiagnosticId$Companion { public *; }
-keep class com.samiiino.gallery.domain.media.MediaKey { public *; }
-keep class com.samiiino.gallery.domain.media.MediaKey$Companion { public *; }
-keep class com.samiiino.gallery.domain.media.MediaKind { public *; }
-keep class com.samiiino.gallery.domain.navigation.RootDestination { public *; }

-dontwarn android.hardware.fingerprint.**
