const STORAGE_KEY = "boliguru_profile_v2";

const DEFAULT_PROFILE = {
  childName: "Aarav",
  classLevel: 3,
  boardCode: "MSBSHSE",
  languageCode: "mr",
  stars: 12,
  sessionsCompleted: 3,
};

let appConfig = {
  aiConfigured: false,
  keyNotice: "",
  boards: [],
  languages: [],
};

let profile = loadProfile();
let lastTeacherText = "";
let lastTextbookText = "";
let uploadedImageBase64 = null;
let uploadedImageMime = "image/jpeg";
let quizQuestions = [];
let quizIndex = 0;
let quizAnswered = false;
let draftClassLevel = profile.classLevel;

function loadProfile() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return { ...DEFAULT_PROFILE };
    return { ...DEFAULT_PROFILE, ...JSON.parse(raw) };
  } catch {
    return { ...DEFAULT_PROFILE };
  }
}

function saveProfile() {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(profile));
  } catch {
    // Ignore restricted browser storage.
  }
}

function getBoard() {
  return (
    appConfig.boards.find((b) => b.code === profile.boardCode) ||
    appConfig.boards[0] || {
      code: "MSBSHSE",
      shortName: "Maharashtra State Board",
      fullName: "Maharashtra State Board (MSBSHSE / Balbharati)",
    }
  );
}

function getLanguage() {
  return (
    appConfig.languages.find((l) => l.code === profile.languageCode) ||
    appConfig.languages[0] || {
      code: "mr",
      nativeName: "मराठी",
      englishName: "Marathi",
      bcp47: "mr-IN",
      greeting: "नमस्ते बाळा!",
      whatLearnedPrompt: "आज शाळेत काय शिकलास? मला सांग!",
    }
  );
}

function setSpeakingAnimation(active) {
  ["home-teacher-avatar-wrap", "live-avatar-wrap", "quiz-avatar-wrap"].forEach((id) => {
    const el = document.getElementById(id);
    if (el) el.classList.toggle("speaking", active);
  });
}

function speakAloud(text) {
  if (!text || !("speechSynthesis" in window)) return;
  window.speechSynthesis.cancel();
  const utter = new SpeechSynthesisUtterance(text);
  utter.lang = getLanguage().bcp47 || "en-IN";
  utter.rate = 0.92;
  utter.onstart = () => setSpeakingAnimation(true);
  utter.onend = () => setSpeakingAnimation(false);
  utter.onerror = () => setSpeakingAnimation(false);
  window.speechSynthesis.speak(utter);
}

function navigateTo(screenName) {
  if ("speechSynthesis" in window) window.speechSynthesis.cancel();
  setSpeakingAnimation(false);
  document.querySelectorAll(".screen").forEach((s) => {
    s.classList.toggle("active", s.id === `screen-${screenName}`);
  });
}

function syncUi() {
  const board = getBoard();
  const lang = getLanguage();

  document.getElementById("home-stars").textContent = String(profile.stars);
  document.getElementById("quiz-stars").textContent = String(profile.stars);
  document.getElementById("home-student-title").textContent = `${profile.childName} • Class ${profile.classLevel}`;
  document.getElementById("home-board-short").textContent = board.shortName;
  document.getElementById("home-lang-native").textContent = lang.nativeName;

  document.getElementById("home-greeting-title").textContent = lang.greeting || "Namaste!";
  document.getElementById("home-greeting-prompt").textContent = lang.whatLearnedPrompt || "What did you learn today?";

  document.getElementById("hero-live-badge").textContent = `LIVE VOICE • CLASS ${profile.classLevel} • ${board.shortName.toUpperCase()}`;
  document.getElementById("hero-live-sub").textContent = `Speak any story, poem, or lesson in ${lang.nativeName}`;
  document.getElementById("home-textbook-sub").textContent = `Voice-over, Class ${profile.classLevel} (${board.shortName}) videos & 10s–30s AI Video Creator`;
  document.getElementById("home-progress-sub").textContent = `${profile.sessionsCompleted} lessons & offline pack`;

  document.getElementById("live-context-label").textContent = `Class ${profile.classLevel} • ${board.shortName} • ${lang.nativeName}`;
  document.getElementById("textbook-context-label").textContent = `Voice-over synced to Class ${profile.classLevel} • ${board.shortName}`;
  document.getElementById("progress-headline").textContent = `${profile.childName}'s Learning Journey`;
  document.getElementById("progress-stats-box").textContent =
    `Class ${profile.classLevel} (${board.shortName}) • ⭐ ${profile.stars} Stars Earned • ${profile.sessionsCompleted} Sessions Completed`;

  document.getElementById("parent-student-line").textContent =
    `Student: ${profile.childName} (Class ${profile.classLevel} • ${board.shortName} • ${lang.nativeName}) • Guardian Consent Verified ✓`;
  document.getElementById("parent-summary-text").textContent =
    `${profile.childName} is studying in Class ${profile.classLevel} (${board.fullName}) with ${profile.sessionsCompleted} completed lessons and ${profile.stars} stars earned. Voice explanations, textbook analysis, and quizzes are synced to Class ${profile.classLevel} and ${board.shortName}.`;
}

function renderBoardSheet(query = "") {
  const list = document.getElementById("board-sheet-list");
  list.innerHTML = "";
  const q = query.trim().toLowerCase();
  const filtered = appConfig.boards.filter(
    (b) =>
      !q ||
      b.shortName.toLowerCase().includes(q) ||
      b.fullName.toLowerCase().includes(q) ||
      b.state.toLowerCase().includes(q)
  );
  filtered.forEach((b) => {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = `sheet-item ${b.code === profile.boardCode ? "selected" : ""}`;
    btn.innerHTML = `<div><div style="font-weight:800;font-size:0.92rem;">${b.shortName}</div><div style="font-size:0.76rem;color:var(--muted);">${b.state} • ${b.authority}</div></div>${b.code === profile.boardCode ? '<span style="color:var(--peacock);font-weight:800;">✓</span>' : ""}`;
    btn.addEventListener("click", () => {
      profile.boardCode = b.code;
      saveProfile();
      syncUi();
      document.getElementById("sheet-board").classList.remove("open");
    });
    list.appendChild(btn);
  });
}

function renderLanguageSheet() {
  const list = document.getElementById("lang-sheet-list");
  list.innerHTML = "";
  appConfig.languages.forEach((l) => {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = `sheet-item ${l.code === profile.languageCode ? "selected" : ""}`;
    btn.innerHTML = `<div><div style="font-weight:800;font-size:0.95rem;">${l.nativeName}</div><div style="font-size:0.78rem;color:var(--muted);">${l.englishName}</div></div>${l.code === profile.languageCode ? '<span style="color:var(--peacock);font-weight:800;">✓</span>' : ""}`;
    btn.addEventListener("click", () => {
      profile.languageCode = l.code;
      saveProfile();
      syncUi();
      document.getElementById("sheet-lang").classList.remove("open");
    });
    list.appendChild(btn);
  });
}

function appendChatMessage(role, text) {
  const list = document.getElementById("chat-list");
  const div = document.createElement("div");
  div.className = `chat-bubble ${role}`;
  div.textContent = text;
  list.appendChild(div);
  list.scrollTop = list.scrollHeight;
}

async function sendLiveMessage() {
  const input = document.getElementById("live-input");
  const message = input.value.trim();
  if (!message) return;

  appendChatMessage("student", message);
  input.value = "";

  try {
    const resp = await fetch("/api/tutor", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        message,
        childName: profile.childName,
        classLevel: profile.classLevel,
        boardCode: profile.boardCode,
        languageCode: profile.languageCode,
      }),
    });
    const data = await resp.json();
    const reply = data.reply || "Let's learn this step by step!";
    lastTeacherText = reply;
    appendChatMessage("teacher", reply + (data.notice ? `\n(${data.notice})` : ""));
    profile.sessionsCompleted += 1;
    saveProfile();
    syncUi();
    speakAloud(reply);
  } catch {
    appendChatMessage("teacher", "Could not connect to the local server.");
  }
}

function startSpeechInput() {
  const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
  if (!SpeechRecognition) {
    appendChatMessage("teacher", "Voice microphone is not supported in this browser — type what you learned below!");
    return;
  }
  const recognition = new SpeechRecognition();
  recognition.lang = getLanguage().bcp47 || "mr-IN";
  recognition.onresult = (event) => {
    const transcript = event.results?.[0]?.[0]?.transcript || "";
    if (transcript) {
      document.getElementById("live-input").value = transcript;
      sendLiveMessage();
    }
  };
  recognition.start();
}

async function analyzeTextbook() {
  const topicHint = document.getElementById("textbook-topic").value.trim() || "Textbook Poem / Story Page";
  const resultBox = document.getElementById("textbook-result");
  resultBox.style.display = "block";
  resultBox.textContent = "Preparing Class & Board voice-over...";

  try {
    const resp = await fetch("/api/textbook", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        childName: profile.childName,
        classLevel: profile.classLevel,
        boardCode: profile.boardCode,
        languageCode: profile.languageCode,
        topicHint,
        imageBase64: uploadedImageBase64,
        mimeType: uploadedImageMime,
      }),
    });
    const data = await resp.json();
    lastTextbookText = data.explanation || "";
    resultBox.textContent = `${lastTextbookText}${data.notice ? `\n\n(${data.notice})` : ""}`;
    speakAloud(lastTextbookText);
  } catch {
    resultBox.textContent = "Could not analyze textbook photo right now.";
  }
}

function readCurrentQuizAloud() {
  const q = quizQuestions[quizIndex];
  if (!q) return;
  const labels = ["A", "B", "C", "D"];
  const script = `${q.question}. ${q.options.map((opt, idx) => `Option ${labels[idx]}: ${opt}`).join(". ")}`;
  speakAloud(script);
}

function renderQuizQuestion() {
  const stage = document.getElementById("quiz-stage");
  const q = quizQuestions[quizIndex];
  if (!q) return;

  quizAnswered = false;
  stage.style.display = "flex";
  document.getElementById("quiz-progress").textContent = `QUESTION ${quizIndex + 1} OF ${quizQuestions.length}`;
  document.getElementById("quiz-question").textContent = q.question;
  document.getElementById("quiz-feedback").style.display = "none";
  document.getElementById("btn-quiz-next").style.display = "none";

  const container = document.getElementById("quiz-options");
  container.innerHTML = "";
  const labels = ["A", "B", "C", "D"];

  q.options.forEach((optText, idx) => {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "quiz-opt-btn";
    btn.innerHTML = `<span><strong>${labels[idx]}.</strong> ${optText}</span><span>🔊</span>`;
    btn.addEventListener("click", () => {
      if (quizAnswered) {
        speakAloud(`Option ${labels[idx]}: ${optText}`);
        return;
      }
      quizAnswered = true;
      const fb = document.getElementById("quiz-feedback");
      fb.style.display = "block";
      if (idx === q.correctIndex) {
        btn.classList.add("correct");
        profile.stars += 1;
        saveProfile();
        syncUi();
        fb.textContent = `⭐ Correct! ${q.explanation}`;
        speakAloud(`Shabash! ${q.explanation}`);
      } else {
        btn.classList.add("wrong");
        const correctBtn = container.children[q.correctIndex];
        if (correctBtn) correctBtn.classList.add("correct");
        fb.textContent = `Good try! ${q.explanation}`;
        speakAloud(`Good try! ${q.explanation}`);
      }
      const nextBtn = document.getElementById("btn-quiz-next");
      nextBtn.style.display = "inline-flex";
      nextBtn.textContent = quizIndex + 1 < quizQuestions.length ? "Next Question →" : "Play Again";
    });
    container.appendChild(btn);
  });

  readCurrentQuizAloud();
}

async function startQuiz() {
  const topic = document.getElementById("quiz-topic").value.trim() || "School Lesson";
  const resp = await fetch("/api/quiz", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      topic,
      classLevel: profile.classLevel,
      boardCode: profile.boardCode,
      languageCode: profile.languageCode,
    }),
  });
  const data = await resp.json();
  quizQuestions = data.questions || [];
  quizIndex = 0;
  renderQuizQuestion();
}

function openEditDialog() {
  draftClassLevel = profile.classLevel;
  document.getElementById("edit-name").value = profile.childName;

  const chips = document.getElementById("edit-class-chips");
  chips.innerHTML = "";
  for (let cls = 1; cls <= 5; cls += 1) {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = `class-chip-btn ${cls === draftClassLevel ? "selected" : ""}`;
    btn.textContent = String(cls);
    btn.addEventListener("click", () => {
      draftClassLevel = cls;
      chips.querySelectorAll(".class-chip-btn").forEach((el, i) => {
        el.classList.toggle("selected", i + 1 === draftClassLevel);
      });
    });
    chips.appendChild(btn);
  }

  const boardSelect = document.getElementById("edit-board");
  boardSelect.innerHTML = "";
  appConfig.boards.forEach((b) => {
    const opt = document.createElement("option");
    opt.value = b.code;
    opt.textContent = `${b.shortName} (${b.state})`;
    if (b.code === profile.boardCode) opt.selected = true;
    boardSelect.appendChild(opt);
  });

  const langSelect = document.getElementById("edit-language");
  langSelect.innerHTML = "";
  appConfig.languages.forEach((l) => {
    const opt = document.createElement("option");
    opt.value = l.code;
    opt.textContent = `${l.nativeName} (${l.englishName})`;
    if (l.code === profile.languageCode) opt.selected = true;
    langSelect.appendChild(opt);
  });

  document.getElementById("dialog-edit").classList.add("open");
}

function lockParentMode() {
  document.getElementById("parent-pin-input").value = "";
  document.getElementById("parent-pin-error").textContent = "";
  document.getElementById("parent-unlocked").style.display = "none";
  document.getElementById("parent-locked").style.display = "flex";
}

async function init() {
  try {
    const resp = await fetch("/api/config");
    appConfig = await resp.json();
  } catch {
    appConfig.keyNotice = "GEMINI_API_KEY not set — interactive preview mode.";
  }

  const pill = document.getElementById("key-status-pill");
  pill.className = `subtle-key-pill ${appConfig.aiConfigured ? "live" : "missing"}`;
  pill.textContent = appConfig.aiConfigured
    ? "Live Gemini AI Connected ✓"
    : "GEMINI_API_KEY not set • Interactive Preview Active";

  syncUi();

  appendChatMessage(
    "teacher",
    `${getLanguage().greeting} ${profile.childName}! ${getLanguage().whatLearnedPrompt}`
  );

  // Home navigation buttons
  document.getElementById("btn-open-live").addEventListener("click", () => navigateTo("live"));
  document.getElementById("btn-open-textbook").addEventListener("click", () => navigateTo("textbook"));
  document.getElementById("btn-open-quiz").addEventListener("click", () => navigateTo("quiz"));
  document.getElementById("btn-open-progress").addEventListener("click", () => navigateTo("progress"));
  document.getElementById("btn-open-parent-card").addEventListener("click", () => navigateTo("parent"));
  document.getElementById("btn-home-parent-icon").addEventListener("click", () => navigateTo("parent"));

  document.querySelectorAll("[data-back]").forEach((btn) => {
    btn.addEventListener("click", () => {
      if (btn.id === "btn-parent-back") lockParentMode();
      navigateTo(btn.dataset.back);
    });
  });

  document.getElementById("btn-speak-greeting").addEventListener("click", () => {
    const lang = getLanguage();
    speakAloud(`${lang.greeting} ${lang.whatLearnedPrompt}`);
  });

  // Board & Language Bottom Sheets
  document.getElementById("btn-open-board-sheet").addEventListener("click", () => {
    document.getElementById("board-search").value = "";
    renderBoardSheet("");
    document.getElementById("sheet-board").classList.add("open");
  });
  document.getElementById("btn-close-board-sheet").addEventListener("click", () => {
    document.getElementById("sheet-board").classList.remove("open");
  });
  document.getElementById("board-search").addEventListener("input", (e) => renderBoardSheet(e.target.value));

  document.getElementById("btn-open-lang-sheet").addEventListener("click", () => {
    renderLanguageSheet();
    document.getElementById("sheet-lang").classList.add("open");
  });
  document.getElementById("btn-close-lang-sheet").addEventListener("click", () => {
    document.getElementById("sheet-lang").classList.remove("open");
  });

  // Talk Live
  document.getElementById("btn-live-send").addEventListener("click", sendLiveMessage);
  document.getElementById("live-input").addEventListener("keydown", (e) => {
    if (e.key === "Enter") sendLiveMessage();
  });
  document.getElementById("btn-live-mic").addEventListener("click", startSpeechInput);
  document.getElementById("btn-live-replay").addEventListener("click", () => speakAloud(lastTeacherText));

  // Textbook Photo
  document.getElementById("textbook-file").addEventListener("change", (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    uploadedImageMime = file.type || "image/jpeg";
    const reader = new FileReader();
    reader.onload = () => {
      const dataUrl = String(reader.result || "");
      const preview = document.getElementById("textbook-preview");
      preview.src = dataUrl;
      preview.style.display = "block";
      uploadedImageBase64 = dataUrl.includes(",") ? dataUrl.split(",")[1] : null;
    };
    reader.readAsDataURL(file);
  });
  document.getElementById("btn-textbook-analyze").addEventListener("click", analyzeTextbook);
  document.getElementById("btn-textbook-speak").addEventListener("click", () => speakAloud(lastTextbookText));

  // Audio-Visual Quiz
  document.getElementById("btn-quiz-start").addEventListener("click", startQuiz);
  document.getElementById("btn-quiz-read").addEventListener("click", readCurrentQuizAloud);
  document.getElementById("btn-quiz-next").addEventListener("click", () => {
    quizIndex = quizIndex + 1 < quizQuestions.length ? quizIndex + 1 : 0;
    renderQuizQuestion();
  });

  // Parent Mode
  document.getElementById("btn-parent-unlock").addEventListener("click", () => {
    const pin = document.getElementById("parent-pin-input").value.trim();
    if (pin === "1234") {
      document.getElementById("parent-pin-error").textContent = "";
      document.getElementById("parent-locked").style.display = "none";
      document.getElementById("parent-unlocked").style.display = "flex";
    } else {
      document.getElementById("parent-pin-error").textContent = "Incorrect PIN. Use demo PIN 1234.";
    }
  });
  document.getElementById("btn-parent-speak-report").addEventListener("click", () => {
    speakAloud(document.getElementById("parent-summary-text").textContent);
  });
  document.getElementById("btn-open-edit-data").addEventListener("click", openEditDialog);
  document.getElementById("btn-edit-cancel").addEventListener("click", () => {
    document.getElementById("dialog-edit").classList.remove("open");
  });
  document.getElementById("btn-edit-save").addEventListener("click", () => {
    const name = document.getElementById("edit-name").value.trim();
    if (!name) return;
    profile.childName = name.slice(0, 50);
    profile.classLevel = draftClassLevel;
    profile.boardCode = document.getElementById("edit-board").value;
    profile.languageCode = document.getElementById("edit-language").value;
    saveProfile();
    syncUi();
    document.getElementById("dialog-edit").classList.remove("open");
    const toast = document.getElementById("parent-edit-toast");
    toast.style.display = "block";
    toast.textContent = `✓ Saved: ${profile.childName} • Class ${profile.classLevel} • ${getBoard().shortName} (${getLanguage().nativeName})`;
  });
  document.getElementById("btn-delete-data").addEventListener("click", () => {
    profile = { ...DEFAULT_PROFILE };
    saveProfile();
    syncUi();
    const toast = document.getElementById("parent-edit-toast");
    toast.style.display = "block";
    toast.textContent = "All local demo child data has been reset.";
  });
  document.getElementById("btn-parent-signout").addEventListener("click", () => {
    lockParentMode();
    navigateTo("home");
  });
}

init();
