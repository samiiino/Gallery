# Used by the release-control test APK.
-keep interface com.samiiino.gallery.diagnostics.DiagnosticSink {
    public *;
}
-keep interface com.samiiino.gallery.diagnostics.DiagnosticStore {
    public *;
}
-keep interface com.samiiino.gallery.diagnostics.DiagnosticCapability {
    public *;
}
-keep interface com.samiiino.gallery.diagnostics.DiagnosticEvent {
    public *;
}
-keep class com.samiiino.gallery.diagnostics.DiagnosticEvent$ExternalFailure {
    public *;
}
-keep class com.samiiino.gallery.diagnostics.DiagnosticComponent {
    public *;
}
-keep class com.samiiino.gallery.diagnostics.DiagnosticExternalFailureCode {
    public *;
}
-keep class com.samiiino.gallery.diagnostics.DiagnosticSeverity {
    public *;
}
-keep class com.samiiino.gallery.diagnostics.DiagnosticExport {
    public *;
}
-keep interface com.samiiino.gallery.diagnostics.DiagnosticExportRequest
-keep class com.samiiino.gallery.diagnostics.DiagnosticExportHandle {
    public *;
}
-keep class com.samiiino.gallery.diagnostics.DiagnosticShareRequest {
    public *;
}
-keep class com.samiiino.gallery.diagnostics.DiagnosticShareRequestFactory {
    public *;
}
