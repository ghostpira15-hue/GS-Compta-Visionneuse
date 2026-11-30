# kotlinx.serialization : conserver les sérialiseurs générés du modèle.
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class fr.gscompta.pulse.core.**$$serializer { *; }
-keepclassmembers class fr.gscompta.pulse.core.** { *** Companion; kotlinx.serialization.KSerializer serializer(...); }
