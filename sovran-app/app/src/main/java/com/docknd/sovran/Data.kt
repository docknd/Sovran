package com.docknd.sovran
import android.content.Context; import androidx.room.*
import androidx.sqlite.db.SupportSQLiteDatabase
@Entity(tableName="memory") data class MemoryItem(@PrimaryKey(autoGenerate=true) val id:Long=0,val text:String,val createdAt:Long=System.currentTimeMillis())
@Dao interface MemoryDao { @Query("SELECT * FROM memory ORDER BY id DESC") suspend fun all():List<MemoryItem>; @Insert suspend fun insert(item:MemoryItem) }
@Database(entities=[MemoryItem::class],version=1,exportSchema=false) abstract class SovranDb:RoomDatabase(){ abstract fun memory():MemoryDao
 companion object{ fun create(ctx:Context)=Room.databaseBuilder(ctx,SovranDb::class.java,"sovran.db")
  .addCallback(object:Callback(){ override fun onOpen(db:SupportSQLiteDatabase){ db.execSQL("PRAGMA recursive_triggers = ON") } })
  .fallbackToDestructiveMigration().build() } }
