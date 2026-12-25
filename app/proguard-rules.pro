# Arabic Video Studio 1.2 release shrinking rules.
# Entry points are also referenced from AndroidManifest.xml; kept
# explicitly so R8 never strips the activity or export service.
-keep class com.arabicvideostudio.app.MainActivity { *; }
-keep class com.arabicvideostudio.app.ExportService { *; }
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
