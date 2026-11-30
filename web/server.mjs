import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const PUBLIC_DIR = path.join(__dirname, "public");

const PORT = Number(
  process.env.APP_PORT ||
    (process.env.PORT && process.env.PORT !== "8080" ? process.env.PORT : 3000)
);
const HOST = process.env.HOST || "0.0.0.0";
const RAW_GEMINI_KEY = (process.env.GEMINI_API_KEY || "").trim();
const IS_GEMINI_CONFIGURED =
  RAW_GEMINI_KEY.length > 10 &&
  !RAW_GEMINI_KEY.toLowerCase().includes("your_") &&
  !RAW_GEMINI_KEY.toLowerCase().includes("placeholder");

const MIME_TYPES = {
  ".html": "text/html; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".js": "application/javascript; charset=utf-8",
  ".json": "application/json; charset=utf-8",
  ".svg": "image/svg+xml",
  ".png": "image/png",
  ".jpg": "image/jpeg",
  ".webp": "image/webp",
  ".ico": "image/x-icon",
  ".ttf": "font/ttf",
};

const ANDROID_ASSET_FALLBACKS = {
  "/assets/teacher_avatar.jpg": path.resolve(__dirname, "../app/src/main/res/drawable/img_boli_guru_teacher_1795849854286.jpg"),
  "/assets/app_icon.jpg": path.resolve(__dirname, "../app/src/main/res/drawable/ic_boliguru_icon_1795849853964.jpg"),
  "/assets/story_banner.jpg": path.resolve(__dirname, "../app/src/main/res/drawable/img_story_banner_1795849855003.jpg"),
  "/fonts/baloo_2.ttf": path.resolve(__dirname, "../app/src/main/res/font/baloo_2.ttf"),
  "/fonts/nunito.ttf": path.resolve(__dirname, "../app/src/main/res/font/nunito.ttf"),
};

const ALL_INDIAN_BOARDS = [
  { code: "CBSE", shortName: "CBSE", fullName: "Central Board of Secondary Education (CBSE)", state: "National (All India)", authority: "NCERT", national: true },
  { code: "CISCE", shortName: "ICSE / CISCE", fullName: "Council for the Indian School Certificate Examinations", state: "National (All India)", authority: "CISCE", national: true },
  { code: "NIOS", shortName: "NIOS", fullName: "National Institute of Open Schooling (NIOS)", state: "National (All India)", authority: "NIOS OBE", national: true },
  { code: "IB", shortName: "IB (PYP)", fullName: "International Baccalaureate Primary Years Programme", state: "International (India)", authority: "IB PYP", national: true },
  { code: "CAMBRIDGE", shortName: "Cambridge Primary", fullName: "Cambridge Assessment International Education", state: "International (India)", authority: "Cambridge Primary", national: true },
  { code: "MSBSHSE", shortName: "Maharashtra State Board", fullName: "Maharashtra State Board (MSBSHSE / Balbharati)", state: "Maharashtra", authority: "Balbharati / SCERT Maharashtra" },
  { code: "BSEAP", shortName: "Andhra Pradesh Board", fullName: "Andhra Pradesh State Board (BSEAP)", state: "Andhra Pradesh", authority: "SCERT Andhra Pradesh" },
  { code: "ARUNACHAL_SCERT", shortName: "Arunachal Pradesh Board", fullName: "SCERT Arunachal Pradesh", state: "Arunachal Pradesh", authority: "SCERT Arunachal / NCERT" },
  { code: "SEBA", shortName: "Assam Board (SEBA)", fullName: "Board of Secondary Education, Assam (SEBA)", state: "Assam", authority: "SCERT Assam" },
  { code: "BSEB", shortName: "Bihar Board (BSEB)", fullName: "Bihar School Examination Board (BSEB)", state: "Bihar", authority: "SCERT Bihar / BSTBPC" },
  { code: "CGBSE", shortName: "Chhattisgarh Board", fullName: "Chhattisgarh Board of Secondary Education (CGBSE)", state: "Chhattisgarh", authority: "SCERT Chhattisgarh" },
  { code: "DBSE", shortName: "Delhi Board (DBSE)", fullName: "Delhi Board of School Education (DBSE)", state: "Delhi (NCT)", authority: "SCERT Delhi / NCERT" },
  { code: "GBSHSE", shortName: "Goa Board (GBSHSE)", fullName: "Goa Board of Secondary Education", state: "Goa", authority: "SCERT Goa" },
  { code: "GSEB", shortName: "Gujarat Board (GSEB)", fullName: "Gujarat Secondary and Higher Secondary Education Board", state: "Gujarat", authority: "GCERT Gujarat" },
  { code: "HBSE", shortName: "Haryana Board (HBSE)", fullName: "Board of School Education Haryana (BSEH)", state: "Haryana", authority: "SCERT Haryana" },
  { code: "HPBOSE", shortName: "Himachal Pradesh Board", fullName: "HP Board of School Education (HPBOSE)", state: "Himachal Pradesh", authority: "SCERT Himachal Pradesh" },
  { code: "JKBOSE", shortName: "Jammu & Kashmir Board", fullName: "J&K Board of School Education (JKBOSE)", state: "Jammu & Kashmir", authority: "JKSCERT" },
  { code: "JAC", shortName: "Jharkhand Board (JAC)", fullName: "Jharkhand Academic Council (JAC)", state: "Jharkhand", authority: "JCERT Jharkhand" },
  { code: "KSEAB", shortName: "Karnataka Board (KSEAB)", fullName: "Karnataka School Examination & Assessment Board", state: "Karnataka", authority: "DSERT / KTBS Karnataka" },
  { code: "KBPE", shortName: "Kerala Board (SCERT)", fullName: "Kerala Board of Public Examinations", state: "Kerala", authority: "SCERT Kerala" },
  { code: "MPBSE", shortName: "Madhya Pradesh Board", fullName: "Board of Secondary Education, MP (MPBSE)", state: "Madhya Pradesh", authority: "SCERT MP" },
  { code: "BSEM", shortName: "Manipur Board (BSEM)", fullName: "Board of Secondary Education Manipur", state: "Manipur", authority: "SCERT Manipur" },
  { code: "MBOSE", shortName: "Meghalaya Board (MBOSE)", fullName: "Meghalaya Board of School Education", state: "Meghalaya", authority: "DERT Meghalaya" },
  { code: "MBSE", shortName: "Mizoram Board (MBSE)", fullName: "Mizoram Board of School Education", state: "Mizoram", authority: "SCERT Mizoram" },
  { code: "NBSE", shortName: "Nagaland Board (NBSE)", fullName: "Nagaland Board of School Education", state: "Nagaland", authority: "SCERT Nagaland" },
  { code: "BSE_ODISHA", shortName: "Odisha Board (BSE)", fullName: "Board of Secondary Education, Odisha", state: "Odisha", authority: "TE & SCERT Odisha" },
  { code: "PSEB", shortName: "Punjab Board (PSEB)", fullName: "Punjab School Education Board (PSEB)", state: "Punjab", authority: "SCERT Punjab" },
  { code: "RBSE", shortName: "Rajasthan Board (RBSE)", fullName: "Board of Secondary Education, Rajasthan", state: "Rajasthan", authority: "RSCERT Rajasthan" },
  { code: "SIKKIM_SCERT", shortName: "Sikkim Board (SCERT)", fullName: "Education Department / SCERT Sikkim", state: "Sikkim", authority: "SCERT Sikkim / NCERT" },
  { code: "TNSB", shortName: "Tamil Nadu Board", fullName: "Tamil Nadu State Board (Samacheer Kalvi)", state: "Tamil Nadu", authority: "SCERT Tamil Nadu" },
  { code: "BSE_TS", shortName: "Telangana Board", fullName: "Board of Secondary Education, Telangana", state: "Telangana", authority: "SCERT Telangana" },
  { code: "TBSE", shortName: "Tripura Board (TBSE)", fullName: "Tripura Board of Secondary Education", state: "Tripura", authority: "SCERT Tripura" },
  { code: "UPMSP", shortName: "Uttar Pradesh Board", fullName: "Uttar Pradesh Madhyamik Shiksha Parishad (UPMSP)", state: "Uttar Pradesh", authority: "SCERT UP" },
  { code: "UBSE", shortName: "Uttarakhand Board (UBSE)", fullName: "Uttarakhand Board of School Education", state: "Uttarakhand", authority: "SCERT Uttarakhand" },
  { code: "WBBSE", shortName: "West Bengal Board", fullName: "West Bengal Board of Primary/Secondary Education", state: "West Bengal", authority: "WBBPE / SCERT West Bengal" },
  { code: "UT_NCERT", shortName: "UT Boards (Chandigarh/Ladakh/Puducherry)", fullName: "Union Territory School Boards", state: "Union Territories", authority: "NCERT / UT Education Dept." },
];

const LANGUAGES = [
  { code: "mr", nativeName: "मराठी", englishName: "Marathi", bcp47: "mr-IN", greeting: "नमस्ते बाळा!", whatLearnedPrompt: "आज शाळेत काय शिकलास? मला सांग!" },
  { code: "hi", nativeName: "हिन्दी", englishName: "Hindi", bcp47: "hi-IN", greeting: "नमस्ते बेटा!", whatLearnedPrompt: "आज स्कूल में क्या सीखा? मुझे बताओ!" },
  { code: "en", nativeName: "English", englishName: "English (India)", bcp47: "en-IN", greeting: "Hello champion!", whatLearnedPrompt: "What did you learn in school today?" },
  { code: "gu", nativeName: "ગુજરાતી", englishName: "Gujarati", bcp47: "gu-IN", greeting: "નમસ્તે દીકરા!", whatLearnedPrompt: "આજે શાળામાં શું શીખ્યા? મને કહો!" },
  { code: "ta", nativeName: "தமிழ்", englishName: "Tamil", bcp47: "ta-IN", greeting: "வணக்கம் செல்லம்!", whatLearnedPrompt: "இன்று பள்ளியில் என்ன கற்றுக்கொண்டாய்?" },
  { code: "te", nativeName: "తెలుగు", englishName: "Telugu", bcp47: "te-IN", greeting: "నమస్తే చిన్నారి!", whatLearnedPrompt: "ఈరోజు స్కూల్లో ఏం నేర్చుకున్నావు?" },
  { code: "kn", nativeName: "ಕನ್ನಡ", englishName: "Kannada", bcp47: "kn-IN", greeting: "ನಮಸ್ಕಾರ ಮಗು!", whatLearnedPrompt: "ಇಂದು ಶಾಲೆಯಲ್ಲಿ ಏನು ಕಲಿತೆ? ಹೇಳು!" },
  { code: "ml", nativeName: "മലയാളം", englishName: "Malayalam", bcp47: "ml-IN", greeting: "നമസ്കാരം മോനേ!", whatLearnedPrompt: "ഇന്ന് സ്കൂളിൽ എന്ത് പഠിച്ചു?" },
  { code: "bn", nativeName: "বাংলা", englishName: "Bengali", bcp47: "bn-IN", greeting: "নমস্কার সোনা!", whatLearnedPrompt: "আজ স্কুলে কী শিখলে? বলো!" },
  { code: "pa", nativeName: "ਪੰਜਾਬੀ", englishName: "Punjabi", bcp47: "pa-IN", greeting: "ਸਤ ਸ੍ਰੀ ਅਕਾਲ!", whatLearnedPrompt: "ਅੱਜ ਸਕੂਲ ਵਿੱਚ ਕੀ ਸਿੱਖਿਆ?" },
  { code: "or", nativeName: "ଓଡ଼ିଆ", englishName: "Odia", bcp47: "or-IN", greeting: "ନମସ୍କାର ପିଲା!", whatLearnedPrompt: "ଆଜି ସ୍କୁଲରେ କଣ ଶିଖିଲ?" },
  { code: "ur", nativeName: "اردو", englishName: "Urdu", bcp47: "ur-IN", greeting: "آداب بیٹا!", whatLearnedPrompt: "آج اسکول میں کیا سیکھا؟" },
];

function sendJson(res, statusCode, payload) {
  const body = JSON.stringify(payload);
  res.writeHead(statusCode, {
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": Buffer.byteLength(body),
    "Cache-Control": "no-store",
  });
  res.end(body);
}

function readJsonBody(req, maxBytes = 8 * 1024 * 1024) {
  return new Promise((resolve, reject) => {
    let total = 0;
    const chunks = [];
    req.on("data", (chunk) => {
      total += chunk.length;
      if (total > maxBytes) {
        reject(new Error("Payload too large"));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on("end", () => {
      try {
        const raw = Buffer.concat(chunks).toString("utf8");
        resolve(raw ? JSON.parse(raw) : {});
      } catch {
        reject(new Error("Invalid JSON body"));
      }
    });
    req.on("error", reject);
  });
}

async function callGeminiIfConfigured(promptText, imageBase64 = null, mimeType = "image/jpeg") {
  if (!IS_GEMINI_CONFIGURED) return null;

  const parts = [{ text: promptText }];
  if (imageBase64) {
    parts.push({
      inline_data: {
        mime_type: mimeType,
        data: imageBase64,
      },
    });
  }

  const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${encodeURIComponent(
    RAW_GEMINI_KEY
  )}`;
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 25000);

  try {
    const resp = await fetch(endpoint, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        contents: [{ role: "user", parts }],
        generationConfig: { temperature: 0.6 },
      }),
      signal: controller.signal,
    });
    if (!resp.ok) {
      throw new Error(`Gemini API HTTP ${resp.status}`);
    }
    const data = await resp.json();
    const text =
      data?.candidates?.[0]?.content?.parts
        ?.map((p) => p.text || "")
        .join("\n")
        .trim() || "";
    return text || null;
  } finally {
    clearTimeout(timeout);
  }
}

function buildOfflineTutorReply({ message, childName, classLevel, boardName, languageCode }) {
  const safeMsg = (message || "today's lesson").trim();
  if (languageCode === "mr") {
    return {
      reply: `शाबास ${childName}! इयत्ता ${classLevel} (${boardName}) साठी "${safeMsg}" हा खूप छान विषय आहे. आधी आपण छोट्या गोष्टीतून समजूया: रोजच्या आयुष्यात हा भाग कुठे दिसतो? आता तू मला तुझ्या शब्दांत सांग, यातून तुला एक गोष्ट कोणती समजली?`,
      followUp: "तुला यातील एखादा कठीण शब्द पुन्हा समजावून सांगू का?",
    };
  }
  if (languageCode === "hi") {
    return {
      reply: `शाबाश ${childName}! कक्षा ${classLevel} (${boardName}) के लिए "${safeMsg}" बहुत अच्छा विषय है। चलो इसे आसान उदाहरण से समझते हैं। अब तुम अपने शब्दों में बताओ कि इसमें से तुम्हें सबसे पहले क्या समझ आया?`,
      followUp: "क्या हम इस पर एक मज़ेदार प्रश्नोत्तरी खेलें?",
    };
  }
  return {
    reply: `Great job, ${childName}! For Class ${classLevel} (${boardName}), "${safeMsg}" is a fun topic to learn step by step. Let's think of an everyday example from home or school. Can you tell me in one short sentence what you remember from this lesson?`,
    followUp: "Would you like to try a 4-option audio quiz on this topic?",
  };
}

function buildOfflineQuiz({ topic, classLevel, boardName, languageCode }) {
  const safeTopic = (topic || "Plants & Nature").trim();
  if (languageCode === "mr") {
    return [
      {
        question: `इयत्ता ${classLevel} (${boardName}): "${safeTopic}" शिकताना कोणती सवय सर्वात चांगली आहे?`,
        options: [
          "धडा मोठ्याने वाचून आपल्या शब्दांत सांगणे",
          "फक्त चित्र बघून पुस्तक बंद करणे",
          "प्रश्न न विचारता तसेच पुढे जाणे",
          "सराव न करता विसरून जाणे",
        ],
        correctIndex: 0,
        explanation: "शाबास! धडा मोठ्याने वाचून आपल्या शब्दांत सांगितल्यास तो कायम लक्षात राहतो.",
      },
      {
        question: "रोपांना अन्न तयार करण्यासाठी कशाची गरज असते?",
        options: ["सूर्यप्रकाश, पाणी आणि हवा", "फक्त खेळणी", "फक्त दगड", "फक्त कागद"],
        correctIndex: 0,
        explanation: "छान! सूर्यप्रकाश, पाणी आणि हवा यामुळे झाडे स्वतःचे अन्न तयार करतात.",
      },
      {
        question: "आपण रोज शाळेतून घरी आल्यावर अभ्यास कसा करावा?",
        options: [
          "रोज थोडा वेळ गोष्ट, कविता आणि प्रश्नोत्तरांतून उजळणी करावी",
          "अजिबात उजळणी करू नये",
          "फक्त परीक्षेच्या आदल्या रात्रीच वाचावे",
          "पुस्तक उघडूच नये",
        ],
        correctIndex: 0,
        explanation: "खूप छान! रोज थोडी उजळणी केल्याने अभ्यास सोपा आणि मजेशीर होतो.",
      },
    ];
  }
  return [
    {
      question: `Class ${classLevel} (${boardName}): What is the best way to remember "${safeTopic}"?`,
      options: [
        "Explain it aloud in your own simple words",
        "Close the book without reading",
        "Skip all practice questions",
        "Never revise after school",
      ],
      correctIndex: 0,
      explanation: "Well done! Speaking a lesson aloud in your own words helps your brain remember it.",
    },
    {
      question: "What do green plants need to make their own food?",
      options: ["Sunlight, water, and air", "Toys and books", "Stones and chalk", "Plastic bottles"],
      correctIndex: 0,
      explanation: "Awesome! Plants use sunlight, water, and air to make food and grow.",
    },
    {
      question: `Which habit helps a Class ${classLevel} student become a super learner?`,
      options: [
        "Asking curious questions and revising a little every day",
        "Hiding homework under the table",
        "Never listening to stories or poems",
        "Guessing without reading",
      ],
      correctIndex: 0,
      explanation: "Superstar answer! Asking questions and revising a little each day makes learning easy.",
    },
  ];
}

function serveStatic(reqPath, res) {
  const cleanPath = reqPath === "/" ? "/index.html" : reqPath.split("?")[0];
  const resolved = path.normalize(path.join(PUBLIC_DIR, cleanPath));
  if (!resolved.startsWith(PUBLIC_DIR)) {
    res.writeHead(403);
    res.end("Forbidden");
    return;
  }
  const sendFile = (filePath) => {
    fs.readFile(filePath, (err, content) => {
      if (err) {
        const fallback = ANDROID_ASSET_FALLBACKS[cleanPath];
        if (fallback && filePath !== fallback) {
          return sendFile(fallback);
        }
        res.writeHead(404, { "Content-Type": "text/plain; charset=utf-8" });
        res.end("Not Found");
        return;
      }
      const ext = path.extname(filePath).toLowerCase();
      res.writeHead(200, {
        "Content-Type": MIME_TYPES[ext] || "application/octet-stream",
        "Cache-Control": "no-cache",
      });
      res.end(content);
    });
  };
  sendFile(resolved);
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url || "/", `http://${req.headers.host || "localhost"}`);

  if (req.method === "GET" && url.pathname === "/api/health") {
    return sendJson(res, 200, {
      status: "ok",
      app: "Boli-Guru",
      aiConfigured: IS_GEMINI_CONFIGURED,
      boardsCount: ALL_INDIAN_BOARDS.length,
      languagesCount: LANGUAGES.length,
    });
  }

  if (req.method === "GET" && url.pathname === "/api/config") {
    return sendJson(res, 200, {
      appName: "Boli-Guru",
      tagline: "Your Personal Teacher. Just Speak and Learn.",
      aiConfigured: IS_GEMINI_CONFIGURED,
      keyNotice: IS_GEMINI_CONFIGURED
        ? "Live Gemini AI connected via GEMINI_API_KEY."
        : "GEMINI_API_KEY not set — running in interactive zero-key preview mode. Set GEMINI_API_KEY in .env for live cloud AI.",
      boards: ALL_INDIAN_BOARDS,
      languages: LANGUAGES,
    });
  }

  if (req.method === "POST" && url.pathname === "/api/tutor") {
    try {
      const body = await readJsonBody(req);
      const childName = String(body.childName || "Aarav").slice(0, 40);
      const classLevel = Math.min(5, Math.max(1, Number(body.classLevel || 3)));
      const board = ALL_INDIAN_BOARDS.find((b) => b.code === body.boardCode) || ALL_INDIAN_BOARDS[0];
      const languageCode = String(body.languageCode || "mr");
      const message = String(body.message || "").trim();

      if (IS_GEMINI_CONFIGURED) {
        try {
          const prompt = `You are Boli-Guru, a warm primary school teacher for ${childName} in Class ${classLevel} (${board.fullName}, ${board.authority}). Reply in simple ${languageCode} suitable for a 6-10 year old child in 3 short sentences, and end with one encouraging question. Student said: "${message}"`;
          const aiText = await callGeminiIfConfigured(prompt);
          if (aiText) {
            return sendJson(res, 200, {
              aiConfigured: true,
              keyMissing: false,
              reply: aiText,
              board: board.shortName,
              classLevel,
            });
          }
        } catch (err) {
          console.error("Gemini tutor fallback:", err.message);
        }
      }

      const fallback = buildOfflineTutorReply({
        message,
        childName,
        classLevel,
        boardName: board.shortName,
        languageCode,
      });
      return sendJson(res, 200, {
        aiConfigured: IS_GEMINI_CONFIGURED,
        keyMissing: !IS_GEMINI_CONFIGURED,
        notice: "API key not set — showing Class & Board synced interactive teacher response.",
        reply: fallback.reply,
        followUp: fallback.followUp,
        board: board.shortName,
        classLevel,
      });
    } catch (err) {
      return sendJson(res, 400, { error: err.message || "Bad request" });
    }
  }

  if (req.method === "POST" && url.pathname === "/api/textbook") {
    try {
      const body = await readJsonBody(req);
      const childName = String(body.childName || "Aarav").slice(0, 40);
      const classLevel = Math.min(5, Math.max(1, Number(body.classLevel || 3)));
      const board = ALL_INDIAN_BOARDS.find((b) => b.code === body.boardCode) || ALL_INDIAN_BOARDS[0];
      const languageCode = String(body.languageCode || "mr");
      const topicHint = String(body.topicHint || "Textbook Poem / Story Page").trim();
      const imageBase64 = typeof body.imageBase64 === "string" ? body.imageBase64 : null;
      const mimeType = typeof body.mimeType === "string" ? body.mimeType : "image/jpeg";

      if (IS_GEMINI_CONFIGURED) {
        try {
          const prompt = `You are Boli-Guru teaching ${childName} (Class ${classLevel}, ${board.fullName}). Analyze this textbook page or topic ("${topicHint}") in simple ${languageCode} for a Class ${classLevel} child. Explain what is on the page in 3-4 simple sentences, give a fun voice-over recitation cue, and ask one check-in question.`;
          const aiText = await callGeminiIfConfigured(prompt, imageBase64, mimeType);
          if (aiText) {
            return sendJson(res, 200, {
              aiConfigured: true,
              keyMissing: false,
              explanation: aiText,
              board: board.shortName,
              classLevel,
              searchQuery: `Class ${classLevel} ${board.shortName} ${topicHint} educational explanation`,
            });
          }
        } catch (err) {
          console.error("Gemini textbook fallback:", err.message);
        }
      }

      const explanation =
        languageCode === "mr"
          ? `छान ${childName}! तू इयत्ता ${classLevel} (${board.shortName}) चा "${topicHint}" चा फोटो अपलोड केलास. यात काय होतं ते आपण सोप्या शब्दांत समजून घेऊया: प्रत्येक ओळ शांतपणे वाचली की कवितेची लय आणि गोष्टीचा अर्थ लगेच कळतो. आता तू सांग, या पानावर तुला कोणती गोष्ट सर्वात जास्त आवडली?`
          : `Great upload, ${childName}! Here is a Class ${classLevel} (${board.shortName}) teacher voice-over for "${topicHint}": read each short line slowly, picture the scene like a mini movie, and tell Boli-Guru in your own words what happened first!`;

      return sendJson(res, 200, {
        aiConfigured: IS_GEMINI_CONFIGURED,
        keyMissing: !IS_GEMINI_CONFIGURED,
        notice: "API key not set — showing Class & Board synced textbook voice-over preview.",
        explanation,
        board: board.shortName,
        classLevel,
        searchQuery: `Class ${classLevel} ${board.shortName} ${topicHint} educational lesson`,
      });
    } catch (err) {
      return sendJson(res, 400, { error: err.message || "Bad request" });
    }
  }

  if (req.method === "POST" && url.pathname === "/api/quiz") {
    try {
      const body = await readJsonBody(req);
      const classLevel = Math.min(5, Math.max(1, Number(body.classLevel || 3)));
      const board = ALL_INDIAN_BOARDS.find((b) => b.code === body.boardCode) || ALL_INDIAN_BOARDS[0];
      const languageCode = String(body.languageCode || "mr");
      const topic = String(body.topic || "School Lesson").trim();

      const questions = buildOfflineQuiz({
        topic,
        classLevel,
        boardName: board.shortName,
        languageCode,
      });

      return sendJson(res, 200, {
        aiConfigured: IS_GEMINI_CONFIGURED,
        keyMissing: !IS_GEMINI_CONFIGURED,
        notice: IS_GEMINI_CONFIGURED
          ? "Audio-Visual Quiz ready."
          : "API key not set — playing built-in Class & Board Audio-Visual Quiz (reads question & 4 options aloud).",
        board: board.shortName,
        classLevel,
        questions,
      });
    } catch (err) {
      return sendJson(res, 400, { error: err.message || "Bad request" });
    }
  }

  if (req.method === "GET") {
    return serveStatic(url.pathname, res);
  }

  res.writeHead(404);
  res.end("Not Found");
});

server.listen(PORT, HOST, () => {
  console.log(`Boli-Guru Web App running at http://${HOST}:${PORT}`);
  console.log(
    IS_GEMINI_CONFIGURED
      ? "Gemini API key detected — live AI enabled."
      : "No GEMINI_API_KEY set — running cleanly in zero-secret interactive mode."
  );
});
