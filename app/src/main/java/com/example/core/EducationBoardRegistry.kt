package com.example.core

data class EducationBoard(
    val code: String,
    val shortName: String,
    val fullName: String,
    val stateOrCategory: String,
    val textbookAuthority: String,
    val isNational: Boolean = false
)

/**
 * Comprehensive registry of National, International, and ALL Indian State & UT School Education
 * Boards so first-time students/parents can select their exact curriculum board during sign-up.
 * Boli-Guru syncs voice explanations, textbook analysis, and Google/YouTube educational filtering
 * strictly to the student's selected Class (1-5) and Education Board.
 */
object EducationBoardRegistry {

    const val DEFAULT_BOARD_CODE = "CBSE"

    val allBoards: List<EducationBoard> = listOf(
        // --- National & International Boards ---
        EducationBoard(
            code = "CBSE",
            shortName = "CBSE",
            fullName = "Central Board of Secondary Education (CBSE)",
            stateOrCategory = "National (All India)",
            textbookAuthority = "NCERT",
            isNational = true
        ),
        EducationBoard(
            code = "CISCE",
            shortName = "ICSE / CISCE",
            fullName = "Council for the Indian School Certificate Examinations (ICSE)",
            stateOrCategory = "National (All India)",
            textbookAuthority = "CISCE Primary Curriculum",
            isNational = true
        ),
        EducationBoard(
            code = "NIOS",
            shortName = "NIOS",
            fullName = "National Institute of Open Schooling (NIOS / OBE)",
            stateOrCategory = "National (All India)",
            textbookAuthority = "NIOS Open Basic Education",
            isNational = true
        ),
        EducationBoard(
            code = "IB",
            shortName = "IB (PYP)",
            fullName = "International Baccalaureate Primary Years Programme (IB PYP)",
            stateOrCategory = "International (India)",
            textbookAuthority = "IB PYP",
            isNational = true
        ),
        EducationBoard(
            code = "CAMBRIDGE",
            shortName = "Cambridge Primary",
            fullName = "Cambridge Assessment International Education (IGCSE / Primary)",
            stateOrCategory = "International (India)",
            textbookAuthority = "Cambridge Primary",
            isNational = true
        ),

        // --- All Indian State & UT Boards (Alphabetical by State/UT) ---
        EducationBoard(
            code = "MSBSHSE",
            shortName = "Maharashtra State Board",
            fullName = "Maharashtra State Board (MSBSHSE / Balbharati)",
            stateOrCategory = "Maharashtra",
            textbookAuthority = "Balbharati / SCERT Maharashtra"
        ),
        EducationBoard(
            code = "BSEAP",
            shortName = "Andhra Pradesh Board",
            fullName = "Andhra Pradesh State Board (BSEAP / SCERT AP)",
            stateOrCategory = "Andhra Pradesh",
            textbookAuthority = "SCERT Andhra Pradesh"
        ),
        EducationBoard(
            code = "ARUNACHAL_SCERT",
            shortName = "Arunachal Pradesh Board",
            fullName = "Directorate of School Education / SCERT Arunachal Pradesh",
            stateOrCategory = "Arunachal Pradesh",
            textbookAuthority = "SCERT Arunachal Pradesh / NCERT"
        ),
        EducationBoard(
            code = "SEBA",
            shortName = "Assam State Board (SEBA)",
            fullName = "Board of Secondary Education, Assam (SEBA / SCERT Assam)",
            stateOrCategory = "Assam",
            textbookAuthority = "SCERT Assam"
        ),
        EducationBoard(
            code = "BSEB",
            shortName = "Bihar Board (BSEB)",
            fullName = "Bihar School Examination Board (BSEB / BSTBPC)",
            stateOrCategory = "Bihar",
            textbookAuthority = "SCERT Bihar / BSTBPC"
        ),
        EducationBoard(
            code = "CGBSE",
            shortName = "Chhattisgarh Board (CGBSE)",
            fullName = "Chhattisgarh Board of Secondary Education (CGBSE)",
            stateOrCategory = "Chhattisgarh",
            textbookAuthority = "SCERT Chhattisgarh"
        ),
        EducationBoard(
            code = "DBSE",
            shortName = "Delhi Board (DBSE)",
            fullName = "Delhi Board of School Education (DBSE / SCERT Delhi)",
            stateOrCategory = "Delhi (NCT)",
            textbookAuthority = "SCERT Delhi / NCERT"
        ),
        EducationBoard(
            code = "GBSHSE",
            shortName = "Goa Board (GBSHSE)",
            fullName = "Goa Board of Secondary and Higher Secondary Education (GBSHSE)",
            stateOrCategory = "Goa",
            textbookAuthority = "SCERT Goa"
        ),
        EducationBoard(
            code = "GSEB",
            shortName = "Gujarat Board (GSEB)",
            fullName = "Gujarat Secondary and Higher Secondary Education Board (GSEB / GCERT)",
            stateOrCategory = "Gujarat",
            textbookAuthority = "GCERT Gujarat"
        ),
        EducationBoard(
            code = "HBSE",
            shortName = "Haryana Board (HBSE)",
            fullName = "Board of School Education Haryana (HBSE / BSEH)",
            stateOrCategory = "Haryana",
            textbookAuthority = "SCERT Haryana"
        ),
        EducationBoard(
            code = "HPBOSE",
            shortName = "Himachal Board (HPBOSE)",
            fullName = "Himachal Pradesh Board of School Education (HPBOSE)",
            stateOrCategory = "Himachal Pradesh",
            textbookAuthority = "HPBOSE / SCERT Himachal"
        ),
        EducationBoard(
            code = "JKBOSE",
            shortName = "Jammu & Kashmir (JKBOSE)",
            fullName = "Jammu and Kashmir State Board of School Education (JKBOSE)",
            stateOrCategory = "Jammu & Kashmir / Ladakh",
            textbookAuthority = "JKBOSE / SCERT J&K"
        ),
        EducationBoard(
            code = "JAC",
            shortName = "Jharkhand Board (JAC)",
            fullName = "Jharkhand Academic Council (JAC / JCERT)",
            stateOrCategory = "Jharkhand",
            textbookAuthority = "JCERT Jharkhand"
        ),
        EducationBoard(
            code = "KSEAB",
            shortName = "Karnataka Board (KSEAB)",
            fullName = "Karnataka School Examination and Assessment Board (KSEAB / KTBS)",
            stateOrCategory = "Karnataka",
            textbookAuthority = "KTBS / DSERT Karnataka"
        ),
        EducationBoard(
            code = "KBPE",
            shortName = "Kerala State Board (SCERT)",
            fullName = "Kerala Board of Public Examinations (KBPE / SCERT Kerala)",
            stateOrCategory = "Kerala",
            textbookAuthority = "SCERT Kerala"
        ),
        EducationBoard(
            code = "MPBSE",
            shortName = "Madhya Pradesh (MPBSE)",
            fullName = "Madhya Pradesh Board of Secondary Education (MPBSE)",
            stateOrCategory = "Madhya Pradesh",
            textbookAuthority = "SCERT Madhya Pradesh / Rajya Shiksha Kendra"
        ),
        EducationBoard(
            code = "BOSEM",
            shortName = "Manipur Board (BOSEM)",
            fullName = "Board of Secondary Education, Manipur (BOSEM)",
            stateOrCategory = "Manipur",
            textbookAuthority = "BOSEM / SCERT Manipur"
        ),
        EducationBoard(
            code = "MBOSE",
            shortName = "Meghalaya Board (MBOSE)",
            fullName = "Meghalaya Board of School Education (MBOSE)",
            stateOrCategory = "Meghalaya",
            textbookAuthority = "MBOSE / DERT Meghalaya"
        ),
        EducationBoard(
            code = "MBSE",
            shortName = "Mizoram Board (MBSE)",
            fullName = "Mizoram Board of School Education (MBSE)",
            stateOrCategory = "Mizoram",
            textbookAuthority = "SCERT Mizoram"
        ),
        EducationBoard(
            code = "NBSE",
            shortName = "Nagaland Board (NBSE)",
            fullName = "Nagaland Board of School Education (NBSE)",
            stateOrCategory = "Nagaland",
            textbookAuthority = "SCERT Nagaland"
        ),
        EducationBoard(
            code = "BSE_ODISHA",
            shortName = "Odisha Board (BSE Odisha)",
            fullName = "Board of Secondary Education, Odisha (BSE Odisha / TE & SCERT)",
            stateOrCategory = "Odisha",
            textbookAuthority = "SCERT Odisha"
        ),
        EducationBoard(
            code = "PSEB",
            shortName = "Punjab Board (PSEB)",
            fullName = "Punjab School Education Board (PSEB)",
            stateOrCategory = "Punjab",
            textbookAuthority = "PSEB / SCERT Punjab"
        ),
        EducationBoard(
            code = "RBSE",
            shortName = "Rajasthan Board (RBSE)",
            fullName = "Board of Secondary Education, Rajasthan (RBSE / BSER)",
            stateOrCategory = "Rajasthan",
            textbookAuthority = "RSCERT Rajasthan"
        ),
        EducationBoard(
            code = "SIKKIM_SCERT",
            shortName = "Sikkim State Board",
            fullName = "Sikkim Board of School Education / SCERT Sikkim",
            stateOrCategory = "Sikkim",
            textbookAuthority = "SCERT Sikkim / NCERT"
        ),
        EducationBoard(
            code = "TNSCERT",
            shortName = "Tamil Nadu Board (Samacheer)",
            fullName = "Tamil Nadu State Board (TNSCERT / Samacheer Kalvi)",
            stateOrCategory = "Tamil Nadu / Puducherry",
            textbookAuthority = "TNSCERT Samacheer Kalvi"
        ),
        EducationBoard(
            code = "TSBSE",
            shortName = "Telangana Board (TSBSE)",
            fullName = "Telangana State Board of Secondary Education (TSBSE / SCERT)",
            stateOrCategory = "Telangana",
            textbookAuthority = "SCERT Telangana"
        ),
        EducationBoard(
            code = "TBSE",
            shortName = "Tripura Board (TBSE)",
            fullName = "Tripura Board of Secondary Education (TBSE / SCERT Tripura)",
            stateOrCategory = "Tripura",
            textbookAuthority = "SCERT Tripura"
        ),
        EducationBoard(
            code = "UPMSP",
            shortName = "UP Board (UPMSP)",
            fullName = "Uttar Pradesh Madhyamik Shiksha Parishad (UPMSP / Basic Shiksha)",
            stateOrCategory = "Uttar Pradesh",
            textbookAuthority = "SCERT Uttar Pradesh / Basic Shiksha Parishad"
        ),
        EducationBoard(
            code = "UBSE",
            shortName = "Uttarakhand Board (UBSE)",
            fullName = "Uttarakhand Board of School Education (UBSE)",
            stateOrCategory = "Uttarakhand",
            textbookAuthority = "SCERT Uttarakhand"
        ),
        EducationBoard(
            code = "WBBSE",
            shortName = "West Bengal Board (WBBSE)",
            fullName = "West Bengal Board of Primary & Secondary Education (WBBPE / WBBSE)",
            stateOrCategory = "West Bengal",
            textbookAuthority = "WBBPE / SCERT West Bengal"
        ),
        EducationBoard(
            code = "UT_CBSE_SCERT",
            shortName = "Union Territory Board (UT)",
            fullName = "UT Education Board (Chandigarh / Andaman & Nicobar / Lakshadweep / DNH & DD)",
            stateOrCategory = "Union Territories",
            textbookAuthority = "NCERT / UT SCERT"
        )
    )

    val nationalBoards: List<EducationBoard>
        get() = allBoards.filter { it.isNational }

    val stateBoards: List<EducationBoard>
        get() = allBoards.filter { !it.isNational }

    fun findByCode(code: String?): EducationBoard {
        val normalized = code?.trim()?.uppercase().orEmpty()
        return allBoards.firstOrNull { it.code.equals(normalized, ignoreCase = true) }
            ?: allBoards.firstOrNull { it.shortName.equals(code?.trim(), ignoreCase = true) }
            ?: allBoards.first()
    }

    fun defaultBoardForLanguage(languageCode: String): EducationBoard {
        val boardCode = when (languageCode.lowercase()) {
            "mr" -> "MSBSHSE"
            "gu" -> "GSEB"
            "ta" -> "TNSCERT"
            "te" -> "TSBSE"
            "kn" -> "KSEAB"
            "ml" -> "KBPE"
            "bn" -> "WBBSE"
            "pa" -> "PSEB"
            "or" -> "BSE_ODISHA"
            "as" -> "SEBA"
            "kok" -> "GBSHSE"
            "mni" -> "BOSEM"
            "ks" -> "JKBOSE"
            "brx" -> "SEBA"
            else -> DEFAULT_BOARD_CODE
        }
        return findByCode(boardCode)
    }

    fun searchBoards(query: String): List<EducationBoard> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return allBoards
        return allBoards.filter { board ->
            board.code.lowercase().contains(q) ||
                board.shortName.lowercase().contains(q) ||
                board.fullName.lowercase().contains(q) ||
                board.stateOrCategory.lowercase().contains(q) ||
                board.textbookAuthority.lowercase().contains(q)
        }
    }
}
