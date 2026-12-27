package com.docknd.sovran
import android.content.Context
import androidx.room.*
import androidx.sqlite.db.SupportSQLiteDatabase
@Entity(tableName="memory") data class MemoryItem(@PrimaryKey(autoGenerate=true) val id:Long=0,val text:String,val createdAt:Long=System.currentTimeMillis())
@Entity(tableName="audit") data class AuditItem(@PrimaryKey(autoGenerate=true) val id:Long=0,val action:String,val decision:String,val createdAt:Long=System.currentTimeMillis())
@Dao interface MemoryDao{
 @Query("SELECT * FROM memory ORDER BY id DESC") suspend fun all():List<MemoryItem>
 @Insert suspend fun insert(item:MemoryItem)
 @Query("DELETE FROM memory WHERE id=:id") suspend fun delete(id:Long)
 @Query("DELETE FROM memory") suspend fun clear()
}
@Dao interface AuditDao{
 @Query("SELECT * FROM audit ORDER BY id DESC LIMIT 200") suspend fun all():List<AuditItem>
 @Insert suspend fun insert(item:AuditItem)
 @Query("DELETE FROM audit") suspend fun clear()
 @Query("DELETE FROM audit WHERE id NOT IN (SELECT id FROM audit ORDER BY id DESC LIMIT 500)") suspend fun prune()
}
@Database(entities=[MemoryItem::class,AuditItem::class],version=2,exportSchema=false)
abstract class SovranDb:RoomDatabase(){
 abstract fun memory():MemoryDao; abstract fun audit():AuditDao
 companion object{ /** Only Db.get() may call this — one shared instance. */ internal fun create(ctx:Context)=Room.databaseBuilder(ctx,SovranDb::class.java,"sovran.db")
  .addCallback(object:Callback(){override fun onOpen(db:SupportSQLiteDatabase){db.execSQL("PRAGMA recursive_triggers = ON")}})
  .fallbackToDestructiveMigration().build() }
}
object Db{ @Volatile private var inst:SovranDb?=null
 fun get(ctx:Context):SovranDb=inst?:synchronized(this){inst?:SovranDb.create(ctx.applicationContext).also{inst=it}} }
object Audit{
 suspend fun log(ctx:Context,action:String,decision:String){runCatching{val d=Db.get(ctx).audit();d.insert(AuditItem(action=scrub(action).take(300),decision=decision.take(80)));d.prune()}}
}
