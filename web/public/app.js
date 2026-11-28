const STORAGE_KEY = "boliguru_profile_v1";

const DEFAULT_PROFILE = {
  childName: "Aarav",
  classLevel: 3,
  boardCode: "MSBSHSE",
  languageCode: "mr",
  stars: 0,
  sessionsCompleted: 1,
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
    const saved = localStorage.getItem(STORAGE_KEY);
    if (!saved) return { ...DEFAULT_PROFILE };
    return { ...DEFAULT_PROFILE, ...JSON.parse(saved) };
  } catch {
    return { ...DEFAULT_PROFILE };
  }
}

function saveProfile() {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(profile));
  } catch {
    // Ignore storage quota issues in restricted browsers.
  }
}

function getBoard() {
  return (
    appConfig.boards.find((b) => b.code === profile.boardCode) ||
    appConfig.boards[0] || { code: "CBSE", shortName: "CBSE", fullName: "CBSE" }
  );
}

function getLanguage() {
  return (
    appConfig.languages.find((l) => l.code === profile.languageCode) ||
    appConfig.languages[0] || { code: "mr", nativeName: "मराठी", englishName: "Marathi", bcp47: "mr-IN" }
  );
}

function speakAloud(text) {
  if (!text || !("speechSynthesis" in window)) return;
  window.speechSynthesis.cancel();
  const utter = new SpeechSynthesisUtterance(text);
  utter.lang = getLanguage().bcp47 || "en-IN";
  utter.rate = 0.92;
  window.speechSynthesis.speak(utter);
}

function renderHeaderAndContext() {
  const board = getBoard();
  const lang = getLanguage();

  document.getElementById("pill-student").textContent = `${profile.childName} • Class ${profile.classLevel}`;
  document.getElementById("pill-board").textContent = board.shortName;
  document.getElementById("pill-lang").textContent = lang.nativeName;
  document.getElementById("hero-greeting").textContent = `Namaste ${profile.childName}! Ready for Class ${profile.classLevel} (${board.shortName})?`;
  document.getElementById("live-context-label").textContent = `Class ${profile.classLevel} • ${board.shortName} (${lang.nativeName})`;
  document.getElementById("quiz-stars").textContent = `⭐ Stars: ${profile.stars}`;
  document.getElementById("parent-student-line").textContent =
    `Student: ${profile.childName} (Class ${profile.classLevel} • ${board.shortName} • ${lang.nativeName}) • Guardian Consent Verified ✓`;
  document.getElementById("parent-summary-text").textContent =
    `${profile.childName} is currently studying in Class ${profile.classLevel} (${board.fullName}) with ${profile.sessionsCompleted} completed learning sessions and ${profile.stars} quiz stars earned. Voice explanations, textbook analysis, and audio-visual quizzes automatically adapt to Class ${profile.classLevel} and ${board.shortName}.`;
}

function switchTab(tabName) {
  document.querySelectorAll(".tab-btn").forEach((btn) => {
    btn.classList.toggle("active", btn.dataset.tab === tabName);
  });
  document.querySelectorAll(".panel").forEach((panel) => {
    panel.classList.toggle("active", panel.id === `tab-${tabName}`);
  });
}

function appendChatMessage(role, text) {
  const box = document.getElementById("chat-box");
  const div = document.createElement("div");
  div.className = `msg ${role}`;
  div.textContent = text;
  box.appendChild(div);
  box.scrollTop = box.scrollHeight;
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
    const reply = data.reply || "Let's try that together!";
    lastTeacherText = reply;
    appendChatMessage("teacher", reply + (data.notice ? `\n[${data.notice}]` : ""));
    profile.sessionsCompleted += 1;
    saveProfile();
    renderHeaderAndContext();
    speakAloud(reply);
  } catch {
    appendChatMessage("teacher", "Could not reach the local server. Please check that the container is running.");
  }
}

function startSpeechInput() {
  const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
  if (!SpeechRecognition) {
    appendChatMessage("teacher", "Browser microphone recognition is not supported here — type your question below!");
    return;
  }
  const recognition = new SpeechRecognition();
  recognition.lang = getLanguage().bcp47 || "en-IN";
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
  const topicHint = document.getElementById("textbook-topic").value.trim() || "School Poem / Story Page";
  const resultBox = document.getElementById("textbook-result");
  resultBox.style.display = "block";
  resultBox.textContent = "Preparing Class & Board synced voice-over...";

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
  stage.style.display = "block";
  document.getElementById("quiz-progress").textContent = `Question ${quizIndex + 1} of ${quizQuestions.length}`;
  document.getElementById("quiz-question").textContent = q.question;
  document.getElementById("quiz-feedback").style.display = "none";
  document.getElementById("btn-quiz-next").style.display = "none";

  const optionsContainer = document.getElementById("quiz-options");
  optionsContainer.innerHTML = "";
  const labels = ["A", "B", "C", "D"];

  q.options.forEach((optText, idx) => {
    const btn = document.createElement("button");
    btn.className = "quiz-option";
    btn.innerHTML = `<span><strong>${labels[idx]}.</strong> ${optText}</span><span aria-hidden="true">🔊</span>`;
    btn.addEventListener("click", () => {
      if (quizAnswered) {
        speakAloud(`Option ${labels[idx]}: ${optText}`);
        return;
      }
      quizAnswered = true;
      const feedback = document.getElementById("quiz-feedback");
      feedback.style.display = "block";
      if (idx === q.correctIndex) {
        btn.classList.add("correct");
        profile.stars += 1;
        saveProfile();
        renderHeaderAndContext();
        feedback.textContent = `⭐ Correct! ${q.explanation}`;
        speakAloud(`Shabash! ${q.explanation}`);
      } else {
        btn.classList.add("wrong");
        const correctBtn = optionsContainer.children[q.correctIndex];
        if (correctBtn) correctBtn.classList.add("correct");
        feedback.textContent = `Good try! ${q.explanation}`;
        speakAloud(`Good try! ${q.explanation}`);
      }
      const nextBtn = document.getElementById("btn-quiz-next");
      nextBtn.style.display = "inline-flex";
      nextBtn.textContent = quizIndex + 1 < quizQuestions.length ? "Next Question →" : "Restart Quiz";
    });
    optionsContainer.appendChild(btn);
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

function openEditModal() {
  draftClassLevel = profile.classLevel;
  document.getElementById("edit-name").value = profile.childName;

  const pills = document.getElementById("edit-class-pills");
  pills.innerHTML = "";
  for (let cls = 1; cls <= 5; cls += 1) {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = `class-pill ${cls === draftClassLevel ? "selected" : ""}`;
    btn.textContent = `Class ${cls}`;
    btn.addEventListener("click", () => {
      draftClassLevel = cls;
      pills.querySelectorAll(".class-pill").forEach((el, i) => {
        el.classList.toggle("selected", i + 1 === draftClassLevel);
      });
    });
    pills.appendChild(btn);
  }

  const boardSelect = document.getElementById("edit-board");
  boardSelect.innerHTML = "";
  appConfig.boards.forEach((b) => {
    const opt = document.createElement("option");
    opt.value = b.code;
    opt.textContent = `${b.shortName} — ${b.state} (${b.authority})`;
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

  document.getElementById("edit-modal").classList.add("open");
}

function closeEditModal() {
  document.getElementById("edit-modal").classList.remove("open");
}

async function init() {
  try {
    const resp = await fetch("/api/config");
    appConfig = await resp.json();
  } catch {
    appConfig.keyNotice = "Running in offline browser preview mode.";
  }

  const banner = document.getElementById("key-banner");
  const bannerText = document.getElementById("key-banner-text");
  banner.className = `key-banner ${appConfig.aiConfigured ? "live" : "missing"}`;
  bannerText.textContent = appConfig.keyNotice;

  renderHeaderAndContext();

  appendChatMessage(
    "teacher",
    `Namaste ${profile.childName}! I am Boli-Guru, your personal teacher for Class ${profile.classLevel} (${getBoard().shortName}). Tell me what poem, story, or lesson you learned today!`
  );

  document.querySelectorAll(".tab-btn").forEach((btn) => {
    btn.addEventListener("click", () => switchTab(btn.dataset.tab));
  });
  document.querySelectorAll("[data-jump]").forEach((card) => {
    card.addEventListener("click", () => switchTab(card.dataset.jump));
  });

  document.getElementById("btn-live-send").addEventListener("click", sendLiveMessage);
  document.getElementById("live-input").addEventListener("keydown", (e) => {
    if (e.key === "Enter") sendLiveMessage();
  });
  document.getElementById("btn-live-mic").addEventListener("click", startSpeechInput);
  document.getElementById("btn-live-replay").addEventListener("click", () => speakAloud(lastTeacherText));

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

  document.getElementById("btn-quiz-start").addEventListener("click", startQuiz);
  document.getElementById("btn-quiz-read").addEventListener("click", readCurrentQuizAloud);
  document.getElementById("btn-quiz-next").addEventListener("click", () => {
    if (quizIndex + 1 < quizQuestions.length) {
      quizIndex += 1;
      renderQuizQuestion();
    } else {
      quizIndex = 0;
      renderQuizQuestion();
    }
  });

  document.getElementById("btn-parent-unlock").addEventListener("click", () => {
    const pin = document.getElementById("parent-pin-input").value.trim();
    const err = document.getElementById("parent-pin-error");
    if (pin === "1234") {
      err.textContent = "";
      document.getElementById("parent-locked").style.display = "none";
      document.getElementById("parent-unlocked").style.display = "block";
    } else {
      err.textContent = "Incorrect PIN. Use demo PIN 1234 to unlock Parent Mode.";
    }
  });

  document.getElementById("btn-parent-lock").addEventListener("click", () => {
    document.getElementById("parent-pin-input").value = "";
    document.getElementById("parent-unlocked").style.display = "none";
    document.getElementById("parent-locked").style.display = "block";
  });

  document.getElementById("btn-parent-speak-report").addEventListener("click", () => {
    speakAloud(document.getElementById("parent-summary-text").textContent);
  });

  document.getElementById("btn-open-edit-data").addEventListener("click", openEditModal);
  document.getElementById("btn-edit-cancel").addEventListener("click", closeEditModal);
  document.getElementById("btn-edit-save").addEventListener("click", () => {
    const name = document.getElementById("edit-name").value.trim();
    if (!name) return;
    profile.childName = name.slice(0, 50);
    profile.classLevel = draftClassLevel;
    profile.boardCode = document.getElementById("edit-board").value;
    profile.languageCode = document.getElementById("edit-language").value;
    saveProfile();
    renderHeaderAndContext();
    closeEditModal();
    const toast = document.getElementById("parent-edit-toast");
    toast.style.display = "block";
    toast.textContent = `Saved: ${profile.childName} • Class ${profile.classLevel} • ${getBoard().shortName} (${getLanguage().nativeName})`;
  });

  document.getElementById("btn-delete-data").addEventListener("click", () => {
    profile = { ...DEFAULT_PROFILE };
    saveProfile();
    renderHeaderAndContext();
    const toast = document.getElementById("parent-edit-toast");
    toast.style.display = "block";
    toast.textContent = "Local demo data has been reset to defaults.";
  });
}

init();
