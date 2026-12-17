# Kakao SDK(#41)가 리플렉션으로 읽는 모델. 카카오 SDK의 안내를 따른다.
-keep class com.kakao.sdk.**.model.* { <fields>; }
-keep class * extends com.google.gson.TypeAdapter
-dontwarn org.bouncycastle.jsse.**
-dontwarn org.conscrypt.*
-dontwarn org.openjsse.**
