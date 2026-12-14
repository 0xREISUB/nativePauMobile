# WorkManager, Room veritabanını yansıma ile oluşturur; R8 boş yapıcıyı silmesin.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
