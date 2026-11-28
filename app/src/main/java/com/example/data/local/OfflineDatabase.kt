package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_lessons")
data class CachedLessonEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0L,
    val title: String,
    val subject: String,
    val topic: String,
    val classLevel: Int,
    val languageCode: String,
    val explanation: String,
    val storyText: String,
    val exampleText: String,
    val practiceQuestion: String,
    val isBuiltIn: Boolean = false,
    val savedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "pending_sync_sessions")
data class PendingSessionEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0L,
    val mode: String,
    val subject: String,
    val topic: String,
    val languageCode: String,
    val summary: String,
    val scorePercent: Int,
    val conceptsUnderstoodCsv: String,
    val conceptsToReviseCsv: String,
    val messageCount: Int,
    val createdAtMillis: Long = System.currentTimeMillis()
)

/**
 * Local offline storage for Class (1-5) + Education Board school textbooks downloaded from
 * official free government portals (eBalbharati, NCERT, DIKSHA, State SCERTs) or imported
 * by the parent/student. Stores both the offline poem/chapter index JSON and optional local PDF path.
 */
@Entity(tableName = "downloaded_textbooks")
data class DownloadedTextbookEntity(
    @PrimaryKey val bookId: String,
    val title: String,
    val subject: String,
    val classLevel: Int,
    val boardCode: String,
    val boardName: String,
    val languageCode: String,
    val publisher: String,
    val sourceUrl: String,
    val officialPortalUrl: String,
    val localPdfPath: String? = null,
    val pageCount: Int = 0,
    val chaptersJson: String = "[]",
    val isDownloaded: Boolean = false,
    val downloadedAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface OfflineLearningDao {
    @Query("SELECT * FROM cached_lessons ORDER BY isBuiltIn ASC, savedAtMillis DESC")
    fun observeAllLessons(): Flow<List<CachedLessonEntity>>

    @Query("SELECT COUNT(*) FROM cached_lessons")
    suspend fun getLessonCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLesson(lesson: CachedLessonEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessons(lessons: List<CachedLessonEntity>)

    @Query("DELETE FROM cached_lessons WHERE isBuiltIn = 0")
    suspend fun clearUserCachedLessons()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPendingSession(session: PendingSessionEntity)

    @Query("SELECT * FROM pending_sync_sessions ORDER BY createdAtMillis ASC")
    suspend fun getPendingSessions(): List<PendingSessionEntity>

    @Query("SELECT COUNT(*) FROM pending_sync_sessions")
    fun observePendingCount(): Flow<Int>

    @Query("DELETE FROM pending_sync_sessions WHERE localId = :localId")
    suspend fun deletePendingSession(localId: Long)

    @Query("DELETE FROM pending_sync_sessions")
    suspend fun clearPendingSessions()

    // --- Board & Class Textbook Library ---

    @Query(
        "SELECT * FROM downloaded_textbooks " +
            "WHERE boardCode = :boardCode AND classLevel = :classLevel " +
            "ORDER BY isDownloaded DESC, subject ASC, title ASC"
    )
    fun observeTextbooksForBoardAndClass(
        boardCode: String,
        classLevel: Int
    ): Flow<List<DownloadedTextbookEntity>>

    @Query("SELECT * FROM downloaded_textbooks ORDER BY isDownloaded DESC, downloadedAtMillis DESC")
    fun observeAllTextbooks(): Flow<List<DownloadedTextbookEntity>>

    @Query("SELECT * FROM downloaded_textbooks WHERE boardCode = :boardCode AND classLevel = :classLevel")
    suspend fun getTextbooksForBoardAndClass(
        boardCode: String,
        classLevel: Int
    ): List<DownloadedTextbookEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTextbook(book: DownloadedTextbookEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTextbooks(books: List<DownloadedTextbookEntity>)

    @Query("DELETE FROM downloaded_textbooks WHERE bookId = :bookId")
    suspend fun deleteTextbookById(bookId: String)

    @Query("DELETE FROM downloaded_textbooks")
    suspend fun clearAllTextbooks()
}

@Database(
    entities = [
        CachedLessonEntity::class,
        PendingSessionEntity::class,
        DownloadedTextbookEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class BoliGuruDatabase : RoomDatabase() {
    abstract fun offlineLearningDao(): OfflineLearningDao

    companion object {
        @Volatile
        private var INSTANCE: BoliGuruDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `downloaded_textbooks` (
                        `bookId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `classLevel` INTEGER NOT NULL,
                        `boardCode` TEXT NOT NULL,
                        `boardName` TEXT NOT NULL,
                        `languageCode` TEXT NOT NULL,
                        `publisher` TEXT NOT NULL,
                        `sourceUrl` TEXT NOT NULL,
                        `officialPortalUrl` TEXT NOT NULL,
                        `localPdfPath` TEXT,
                        `pageCount` INTEGER NOT NULL,
                        `chaptersJson` TEXT NOT NULL,
                        `isDownloaded` INTEGER NOT NULL,
                        `downloadedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`bookId`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): BoliGuruDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BoliGuruDatabase::class.java,
                    "boli_guru_offline_cache.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

object BuiltInCurriculumSeeds {
    val classes1To5Seeds: List<CachedLessonEntity> = listOf(
        CachedLessonEntity(
            title = "How Plants Make Their Food",
            subject = "Science",
            topic = "Photosynthesis & Plants",
            classLevel = 3,
            languageCode = "en",
            explanation = "Green leaves act like tiny kitchens! Plants drink water from the soil through roots, breathe in air through leaves, and use warm sunlight to cook their own food.",
            storyText = "Little Neem sapling Chotu stood in Meera's courtyard. Every morning when the golden sun smiled, Chotu stretched his green leaves, sipped cool water from the roots, and cooked yummy plant food to grow tall and give shade to everyone in the village.",
            exampleText = "Just like your kitchen needs water, vegetables, and fire to cook dal, a green leaf needs water, air, and sunlight to make food!",
            practiceQuestion = "What three things does a green plant need to make its food?",
            isBuiltIn = true
        ),
        CachedLessonEntity(
            title = "पानी का सफर (Water Cycle)",
            subject = "Science",
            topic = "Water Cycle",
            classLevel = 4,
            languageCode = "hi",
            explanation = "सूरज की गर्मी से तालाब और नदी का पानी भाप बनकर ऊपर आसमान में जाता है। ऊपर ठंडा होकर बादल बनता है और फिर बारिश बनकर धरती पर वापस आता है।",
            storyText = "नन्ही बूंद 'बूंदी' गाँव के तालाब में रहती थी। एक दिन सूरज दादा की धूप से वह हल्की भाप बनकर आसमान में उड़ गई! वहाँ दोस्तों के साथ मिलकर उसने बड़ा बादल बनाया और फिर टिप-टिप बारिश बनकर खेतों में खुशी से कूद पड़ी।",
            exampleText = "रसोई में जब गरम पानी के बर्तन पर ढक्कन रखते हैं, तो भाप ऊपर जाकर पानी की बूंदें बन जाती है — बिल्कुल बारिश की तरह!",
            practiceQuestion = "सूरज की गर्मी से तालाब का पानी ऊपर किस रूप में जाता है?",
            isBuiltIn = true
        ),
        CachedLessonEntity(
            title = "भाकरी आणि अपूर्णांक (Fractions with Chapati)",
            subject = "Mathematics",
            topic = "Fractions",
            classLevel = 3,
            languageCode = "mr",
            explanation = "जेव्हा आपण एक पूर्ण भाकरी दोन समान भागांत वाटतो, तेव्हा प्रत्येक भागाला अर्धा (1/2) म्हणतात. चार समान भाग केले तर प्रत्येक भाग पाव (1/4) असतो.",
            storyText = "आजीने गरमागरम भाकरी केली. राजू आणि राणी दोघांनाही भूक लागली होती. आजीने भाकरीचे दोन बरोबर समान भाग केले — दोघांना अर्धी म्हणजेच 1/2 भाकरी मिळाली! मग त्यांचा मित्र सोन्या आला, म्हणून आजीने चार भाग केले.",
            exampleText = "एक संपूर्ण सफरचंद किंवा भाकरी समान तुकड्यांमध्ये वाटणे म्हणजेच अपूर्णांक!",
            practiceQuestion = "एक भाकरी चार मित्रांमध्ये समान वाटली तर प्रत्येकाला किती भाग मिळेल?",
            isBuiltIn = true
        ),
        CachedLessonEntity(
            title = "Mango Basket Multiplication",
            subject = "Mathematics",
            topic = "Multiplication",
            classLevel = 2,
            languageCode = "en",
            explanation = "Multiplication is fast repeated addition! If you have 4 baskets and each basket holds 3 ripe mangoes, 4 x 3 means adding 3 four times: 3 + 3 + 3 + 3 = 12 mangoes.",
            storyText = "During summer in Nagpur, Kabir helped his grandfather pack mangoes. Instead of counting every mango one by one, Dada showed him a magic trick: 5 baskets with 4 mangoes each equals 5 times 4 = 20 sweet mangoes!",
            exampleText = "Counting 3 pairs of slippers at the doorstep: 3 x 2 = 6 slippers!",
            practiceQuestion = "If there are 4 plates and each plate has 5 laddoos, how many laddoos are there in total?",
            isBuiltIn = true
        ),
        CachedLessonEntity(
            title = "Clean Hands, Healthy Village",
            subject = "EVS",
            topic = "Cleanliness & Hygiene",
            classLevel = 1,
            languageCode = "en",
            explanation = "Washing hands with soap before eating and after playing washes away invisible germs that can make our tummy ache. Keeping drinking water covered keeps it clean and safe.",
            storyText = "Rani loved playing with marbles in the soil. One day she learned from Boli-Guru that tiny invisible germs hide under fingernails. Now she sings a 20-second song while rubbing soap bubbles before every meal!",
            exampleText = "Washing hands with soap for 20 seconds before lunch and covering the earthen matka water pot.",
            practiceQuestion = "When are two important times we must wash our hands with soap?",
            isBuiltIn = true
        ),
        CachedLessonEntity(
            title = "Our Solar System Journey",
            subject = "Science",
            topic = "Solar System",
            classLevel = 5,
            languageCode = "en",
            explanation = "The Sun is a huge glowing star at the center. Eight planets travel around the Sun in paths called orbits. Our Earth is the third planet and has air, water, and life!",
            storyText = "Asha climbed into an imaginary paper rocket with her notebook. First she waved at tiny Mercury, zoomed past bright Venus, and looked back at our beautiful blue-and-green home, Earth, spinning gently around the warm Sun.",
            exampleText = "Think of the Sun as a bright diya in the middle of a courtyard and planets walking around it in big circles.",
            practiceQuestion = "Which planet is third from the Sun and has liquid water and life?",
            isBuiltIn = true
        )
    )
}
