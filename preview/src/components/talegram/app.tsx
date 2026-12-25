import { useEffect, useMemo, useRef, useState, type CSSProperties, type PointerEvent as ReactPointerEvent, type ReactNode, type SyntheticEvent } from "react";
import { createPortal } from "react-dom";
import {
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  ChevronUp,
  Download,
  EyeOff,
  HardDrive,
  Info,
  Languages,
  LayoutGrid,
  Link2,
  List,
  Lock as LockIcon,
  LogOut,
  Monitor,
  Moon,
  RefreshCw,
  RotateCw,
  Rss,
  Search,
  Settings as SettingsIcon,
  Shield,
  SlidersHorizontal,
  Sun,
  UserRound,
  X,
} from "lucide-react";

type Tab = "channels" | "link" | "settings";
type Page =
  | "root"
  | "account"
  | "storage"
  | "hidden"
  | "security"
  | "appearance"
  | "customize"
  | "language"
  | "downloads"
  | "updates"
  | "about";
type Stage = "lock" | "creds" | "phone" | "code" | "password" | "app";
type ThemeMode = "dark" | "light" | "system";
type ColorKey =
  | "primary"
  | "secondary"
  | "accent"
  | "background"
  | "surface"
  | "text"
  | "icon"
  | "button"
  | "nav"
  | "search";

type Channel = { id: number; title: string; user: string; members: string; private: boolean };
type Media = { id: number; video: boolean; title: string; dur: string; size: string; hue: number };
type Job = { id: string; name: string; progress: number; status: "running" | "done" | "failed" | "cancelled" };

const CHANNELS: Channel[] = [
  { id: 1, title: "Northline Archive", user: "northline", members: "128.4K", private: false },
  { id: 2, title: "Quiet Reels", user: "", members: "2,410", private: true },
  { id: 3, title: "Harbor Notes", user: "harbornotes", members: "56.2K", private: false },
  { id: 4, title: "Glassroom", user: "glassroom", members: "9,884", private: false },
  { id: 5, title: "Night Market", user: "", members: "640", private: true },
  { id: 6, title: "Paper Lanterns", user: "lanterns", members: "33.1K", private: false },
];

const COLOR_FIELDS: { key: ColorKey; label: string }[] = [
  { key: "primary", label: "Primary" },
  { key: "secondary", label: "Secondary" },
  { key: "accent", label: "Accent" },
  { key: "background", label: "Background" },
  { key: "surface", label: "Surface" },
  { key: "text", label: "Text" },
  { key: "icon", label: "Icon" },
  { key: "button", label: "Button" },
  { key: "nav", label: "Selected navigation" },
  { key: "search", label: "Search bar" },
];

type Lang = "en" | "bn" | "hi" | "en-GB" | "pt" | "es";

const LANGS: { id: Lang; native: string; note: string }[] = [
  { id: "en", native: "English", note: "English" },
  { id: "bn", native: "বাংলা", note: "Bangla" },
  { id: "hi", native: "हिन्दी", note: "Hindi" },
  { id: "en-GB", native: "English (UK)", note: "United Kingdom" },
  { id: "pt", native: "Português", note: "Portuguese" },
  { id: "es", native: "Español", note: "Spanish" },
];

const EN: Record<string, string> = {
  settings: "Settings",
  accountGroup: "Account",
  privacy: "Privacy",
  look: "Look",
  files: "Files",
  aboutGroup: "About",
  account: "Account details",
  accountHint: "Name, username, phone",
  security: "Security",
  securityHint: "PIN, biometric, lock",
  hidden: "Hidden channels",
  hiddenHint: "Hidden only in this app",
  appearance: "Appearance",
  appearanceHint: "Dark, light, or system",
  customize: "Customize",
  customizeHint: "Colors, size, list or grid",
  language: "Language",
  languageHint: "English, Bangla, Hindi, and more",
  storage: "Storage",
  storageHint: "Cache and space limit",
  downloads: "Downloads",
  downloadsHint: "Folder and history",
  about: "App info",
  aboutHint: "Version, credit, GitHub",
  logout: "Logout",
  navChannels: "My Channels",
  navLink: "Open Link",
  navSettings: "Settings",
  tagSize: "Tag size",
  previewSize: "Preview size",
  crop: "Crop thumbnails",
  list: "List",
  grid: "Grid",
  reset: "Reset to default",
  yourColor: "Your own color",
  useColor: "Use this color",
  hexHint: "Type a hex color, or drag the bars",
  primary: "Primary",
  secondary: "Secondary",
  accent: "Accent",
  background: "Background",
  surface: "Surface",
  text: "Text",
  icon: "Icon",
  button: "Button",
  nav: "Selected navigation",
  search: "Search bar",
  updates: "Updates",
  updatesHint: "New GitHub releases show up here",
  noUpdates: "No release yet. Publish a release on your GitHub and it will show up here on its own.",
  updatesFail: "Could not reach GitHub. Try again in a moment.",
  checking: "Checking GitHub…",
  viewGitHub: "View on GitHub",
  currentVersion: "This build",
  refresh: "Refresh",
};

const UK: Record<string, string> = {
  customize: "Customise",
  customizeHint: "Colours, size, list or grid",
  yourColor: "Your own colour",
  useColor: "Use this colour",
  hexHint: "Type a hex colour, or drag the bars",
};

const BN: Record<string, string> = {
  settings: "সেটিংস",
  accountGroup: "অ্যাকাউন্ট",
  privacy: "গোপনীয়তা",
  look: "চেহারা",
  files: "ফাইল",
  aboutGroup: "পরিচিতি",
  account: "অ্যাকাউন্টের বিবরণ",
  accountHint: "নাম, ইউজারনেম, ফোন",
  security: "নিরাপত্তা",
  securityHint: "পিন, বায়োমেট্রিক, লক",
  hidden: "লুকানো চ্যানেল",
  hiddenHint: "শুধু এই অ্যাপে লুকানো",
  appearance: "দেখার ধরন",
  appearanceHint: "ডার্ক, লাইট বা সিস্টেম",
  customize: "কাস্টমাইজ",
  customizeHint: "রঙ, সাইজ, লিস্ট বা গ্রিড",
  language: "ভাষা",
  languageHint: "ইংরেজি, বাংলা, হিন্দি ও আরও",
  storage: "স্টোরেজ",
  storageHint: "ক্যাশ ও জায়গার সীমা",
  downloads: "ডাউনলোড",
  downloadsHint: "ফোল্ডার ও ইতিহাস",
  about: "অ্যাপ তথ্য",
  aboutHint: "ভার্সন, ক্রেডিট, গিটহাব",
  logout: "লগ আউট",
  navChannels: "আমার চ্যানেল",
  navLink: "লিংক খুলুন",
  navSettings: "সেটিংস",
  tagSize: "ট্যাগ সাইজ",
  previewSize: "প্রিভিউ সাইজ",
  crop: "থাম্বনেইল কাটুন",
  list: "লিস্ট",
  grid: "গ্রিড",
  reset: "ডিফল্টে ফেরত",
  yourColor: "নিজের রঙ",
  useColor: "এই রঙ ব্যবহার করুন",
  hexHint: "হেক্স লিখুন, অথবা বার টেনে নিন",
  primary: "প্রাইমারি",
  secondary: "সেকেন্ডারি",
  accent: "অ্যাকসেন্ট",
  background: "ব্যাকগ্রাউন্ড",
  surface: "সারফেস",
  text: "লেখা",
  icon: "আইকন",
  button: "বাটন",
  nav: "সিলেক্টেড নেভিগেশন",
  search: "সার্চ বার",
  updates: "আপডেট",
  updatesHint: "GitHub-এর নতুন রিলিজ এখানে আসবে",
  noUpdates: "এখনো কোনো রিলিজ নেই। GitHub-এ রিলিজ দিলে সেটা এখানে নিজে থেকে আসবে।",
  updatesFail: "GitHub-এ পৌঁছানো যায়নি। একটু পরে আবার চেষ্টা করুন।",
  checking: "GitHub দেখা হচ্ছে…",
  viewGitHub: "GitHub-এ দেখুন",
  currentVersion: "এই বিল্ড",
  refresh: "রিফ্রেশ",
};

const HI: Record<string, string> = {
  settings: "सेटिंग्स",
  accountGroup: "खाता",
  privacy: "गोपनीयता",
  look: "रूप",
  files: "फ़ाइलें",
  aboutGroup: "परिचय",
  account: "खाते का विवरण",
  accountHint: "नाम, यूज़रनेम, फ़ोन",
  security: "सुरक्षा",
  securityHint: "पिन, बायोमेट्रिक, लॉक",
  hidden: "छिपे चैनल",
  hiddenHint: "सिर्फ़ इस ऐप में छिपे",
  appearance: "दिखावट",
  appearanceHint: "डार्क, लाइट या सिस्टम",
  customize: "कस्टमाइज़",
  customizeHint: "रंग, आकार, लिस्ट या ग्रिड",
  language: "भाषा",
  languageHint: "अंग्रेज़ी, बांग्ला, हिंदी और अन्य",
  storage: "स्टोरेज",
  storageHint: "कैश और जगह की सीमा",
  downloads: "डाउनलोड",
  downloadsHint: "फ़ोल्डर और इतिहास",
  about: "ऐप जानकारी",
  aboutHint: "वर्ज़न, क्रेडिट, गिटहब",
  logout: "लॉग आउट",
  navChannels: "मेरे चैनल",
  navLink: "लिंक खोलें",
  navSettings: "सेटिंग्स",
  tagSize: "टैग आकार",
  previewSize: "प्रीव्यू आकार",
  crop: "थंबनेल काटें",
  list: "लिस्ट",
  grid: "ग्रिड",
  reset: "डिफ़ॉल्ट पर लौटें",
  yourColor: "अपना रंग",
  useColor: "यह रंग लगाएँ",
  hexHint: "हेक्स लिखें, या बार खींचें",
  primary: "प्राथमिक",
  secondary: "द्वितीयक",
  accent: "एक्सेंट",
  background: "बैकग्राउंड",
  surface: "सतह",
  text: "लेख",
  icon: "आइकन",
  button: "बटन",
  nav: "चुना नेविगेशन",
  search: "खोज बार",
  updates: "अपडेट",
  updatesHint: "GitHub की नई रिलीज़ यहाँ आएगी",
  noUpdates: "अभी कोई रिलीज़ नहीं। GitHub पर रिलीज़ देने पर वह यहाँ अपने आप आ जाएगी।",
  updatesFail: "GitHub तक पहुँच नहीं बनी। थोड़ी देर बाद फिर कोशिश करें।",
  checking: "GitHub देखा जा रहा है…",
  viewGitHub: "GitHub पर देखें",
  currentVersion: "यह बिल्ड",
  refresh: "रीफ़्रेश",
};

const PT: Record<string, string> = {
  settings: "Definições",
  accountGroup: "Conta",
  privacy: "Privacidade",
  look: "Aspeto",
  files: "Ficheiros",
  aboutGroup: "Sobre",
  account: "Detalhes da conta",
  accountHint: "Nome, nome de utilizador, telefone",
  security: "Segurança",
  securityHint: "PIN, biometria, bloqueio",
  hidden: "Canais ocultos",
  hiddenHint: "Ocultos só nesta app",
  appearance: "Aparência",
  appearanceHint: "Escuro, claro ou sistema",
  customize: "Personalizar",
  customizeHint: "Cores, tamanho, lista ou grelha",
  language: "Idioma",
  languageHint: "Inglês, bangla, hindi e mais",
  storage: "Armazenamento",
  storageHint: "Cache e limite de espaço",
  downloads: "Transferências",
  downloadsHint: "Pasta e histórico",
  about: "Informação da app",
  aboutHint: "Versão, crédito, GitHub",
  logout: "Terminar sessão",
  navChannels: "Os meus canais",
  navLink: "Abrir ligação",
  navSettings: "Definições",
  tagSize: "Tamanho da etiqueta",
  previewSize: "Tamanho da pré-visualização",
  crop: "Cortar miniaturas",
  list: "Lista",
  grid: "Grelha",
  reset: "Repor predefinição",
  yourColor: "A sua cor",
  useColor: "Usar esta cor",
  hexHint: "Escreva um hex, ou arraste as barras",
  primary: "Primária",
  secondary: "Secundária",
  accent: "Destaque",
  background: "Fundo",
  surface: "Superfície",
  text: "Texto",
  icon: "Ícone",
  button: "Botão",
  nav: "Navegação selecionada",
  search: "Barra de pesquisa",
  updates: "Atualizações",
  updatesHint: "Novas releases do GitHub aparecem aqui",
  noUpdates: "Ainda não há release. Publique uma no GitHub e ela aparece aqui sozinha.",
  updatesFail: "Não foi possível contactar o GitHub. Tente de novo daqui a pouco.",
  checking: "A verificar o GitHub…",
  viewGitHub: "Ver no GitHub",
  currentVersion: "Esta versão",
  refresh: "Atualizar",
};

const ES: Record<string, string> = {
  settings: "Ajustes",
  accountGroup: "Cuenta",
  privacy: "Privacidad",
  look: "Aspecto",
  files: "Archivos",
  aboutGroup: "Acerca de",
  account: "Detalles de la cuenta",
  accountHint: "Nombre, usuario, teléfono",
  security: "Seguridad",
  securityHint: "PIN, biometría, bloqueo",
  hidden: "Canales ocultos",
  hiddenHint: "Ocultos solo en esta app",
  appearance: "Apariencia",
  appearanceHint: "Oscuro, claro o sistema",
  customize: "Personalizar",
  customizeHint: "Colores, tamaño, lista o cuadrícula",
  language: "Idioma",
  languageHint: "Inglés, bengalí, hindi y más",
  storage: "Almacenamiento",
  storageHint: "Caché y límite de espacio",
  downloads: "Descargas",
  downloadsHint: "Carpeta e historial",
  about: "Info de la app",
  aboutHint: "Versión, crédito, GitHub",
  logout: "Cerrar sesión",
  navChannels: "Mis canales",
  navLink: "Abrir enlace",
  navSettings: "Ajustes",
  tagSize: "Tamaño de etiqueta",
  previewSize: "Tamaño de vista previa",
  crop: "Recortar miniaturas",
  list: "Lista",
  grid: "Cuadrícula",
  reset: "Restablecer",
  yourColor: "Tu propio color",
  useColor: "Usar este color",
  hexHint: "Escribe un hex o arrastra las barras",
  primary: "Primario",
  secondary: "Secundario",
  accent: "Acento",
  background: "Fondo",
  surface: "Superficie",
  text: "Texto",
  icon: "Icono",
  button: "Botón",
  nav: "Navegación seleccionada",
  search: "Barra de búsqueda",
  updates: "Actualizaciones",
  updatesHint: "Las nuevas releases de GitHub aparecen aquí",
  noUpdates: "Todavía no hay una release. Publícala en GitHub y aparecerá aquí sola.",
  updatesFail: "No se pudo contactar con GitHub. Inténtalo de nuevo en un momento.",
  checking: "Consultando GitHub…",
  viewGitHub: "Ver en GitHub",
  currentVersion: "Esta versión",
  refresh: "Actualizar",
};

const PACK: Record<Lang, Record<string, string>> = { en: EN, "en-GB": UK, bn: BN, hi: HI, pt: PT, es: ES };

function tr(lang: Lang, key: string) {
  return PACK[lang][key] ?? EN[key] ?? key;
}

const SWATCHES = [
  "#0f766e", "#14b8a6", "#7ee0c6", "#064e3b", "#22c55e", "#84cc16", "#166534", "#a3e635",
  "#e7c36a", "#f59e0b", "#f97316", "#ef4444", "#e11d48", "#ec4899", "#fb7185", "#9f1239",
  "#a855f7", "#7c3aed", "#6366f1", "#3b82f6", "#1d4ed8", "#0ea5e9", "#06b6d4", "#155e75",
  "#f4f1ea", "#e7e2d6", "#cbd5e1", "#94a3b8", "#64748b", "#334155", "#1c1915", "#12151c",
  "#ffffff", "#0b0d12", "#b45309", "#4c1d95", "#be123c", "#0f172a", "#fef3c7", "#d1fae5",
];

function hslToHex(h: number, s: number, l: number) {
  const sat = s / 100;
  const lit = l / 100;
  const a = sat * Math.min(lit, 1 - lit);
  const f = (n: number) => {
    const k = (n + h / 30) % 12;
    return lit - a * Math.max(-1, Math.min(k - 3, Math.min(9 - k, 1)));
  };
  const hex = (x: number) => Math.round(255 * x).toString(16).padStart(2, "0");
  return `#${hex(f(0))}${hex(f(8))}${hex(f(4))}`;
}

function cleanHex(value: string) {
  const raw = value.trim();
  const withHash = raw.startsWith("#") ? raw : `#${raw}`;
  return /^#[0-9a-fA-F]{6}$/.test(withHash) ? withHash.toLowerCase() : null;
}

function dragBar(e: ReactPointerEvent<HTMLDivElement>, apply: (t: number) => void) {
  const el = e.currentTarget;
  const read = (ev: PointerEvent) => {
    const box = el.getBoundingClientRect();
    apply(Math.min(1, Math.max(0, (ev.clientX - box.left) / Math.max(1, box.width))));
  };
  read(e.nativeEvent);
  const move = (ev: PointerEvent) => read(ev);
  const up = () => {
    window.removeEventListener("pointermove", move);
    window.removeEventListener("pointerup", up);
  };
  window.addEventListener("pointermove", move);
  window.addEventListener("pointerup", up);
}

function mediaFor(channelId: number): Media[] {
  return Array.from({ length: 12 }, (_, i) => ({
    id: channelId * 100 + i,
    video: i % 3 !== 2,
    title: ["Evening cut", "Wide shot", "Still frame", "Night pass", "Close study"][i % 5] + ` ${i + 1}`,
    dur: `${1 + (i % 4)}:${String((i * 7) % 60).padStart(2, "0")}`,
    size: `${20 + i * 8} MB`,
    hue: (channelId * 36 + i * 18) % 360,
  }));
}

function basePalette(dark: boolean): Record<ColorKey | "onButton", string> {
  return dark
    ? {
        primary: "#7ee0c6",
        secondary: "#9aa7b8",
        accent: "#e7c36a",
        background: "#07080d",
        surface: "#141821",
        text: "#f4f1ea",
        icon: "#e7e4dc",
        button: "#7ee0c6",
        nav: "#7ee0c6",
        search: "#1c2230",
        onButton: "#07211a",
      }
    : {
        primary: "#0f766e",
        secondary: "#526272",
        accent: "#8a5a10",
        background: "#f4f1ea",
        surface: "#fffcf7",
        text: "#16181d",
        icon: "#1c2430",
        button: "#0f766e",
        nav: "#0f766e",
        search: "#ffffff",
        onButton: "#f7fffc",
      };
}

export function TalegramApp({ opened = false }: { opened?: boolean }) {
  const [stage, setStage] = useState<Stage>(opened ? "app" : "lock");
  const [tab, setTab] = useState<Tab>("channels");
  const [page, setPage] = useState<Page>("root");
  const [channel, setChannel] = useState<Channel | null>(null);
  const [held, setHeld] = useState<Channel | null>(null);
  const [channelInfo, setChannelInfo] = useState<Channel | null>(null);
  const [copied, setCopied] = useState("");
  const [viewer, setViewer] = useState<{ index: number; video: boolean } | null>(null);
  const [mode, setMode] = useState<ThemeMode>("system");
  const [lang, setLang] = useState<Lang>("en");
  const [systemDark, setSystemDark] = useState(true);
  const [overrides, setOverrides] = useState<Partial<Record<ColorKey, string>>>({});
  const [tag, setTag] = useState(1);
  const [preview, setPreview] = useState(1);
  const [crop, setCrop] = useState(true);
  const [grid, setGrid] = useState(false);
  const [query, setQuery] = useState("");
  const [filter, setFilter] = useState("");
  const [link, setLink] = useState("");
  const [linkError, setLinkError] = useState("");
  const [hidden, setHidden] = useState<{ id: number; title: string }[]>([]);
  const [pinOn, setPinOn] = useState(false);
  const [pin, setPin] = useState("");
  const [bioOn, setBioOn] = useState(false);
  const [bgSec, setBgSec] = useState(false);
  const [covered, setCovered] = useState(false);
  const [cap, setCap] = useState(200);
  const [cacheNote, setCacheNote] = useState("");
  const [folder, setFolder] = useState("Movies or Pictures / TalegramStream");
  const [askFolder, setAskFolder] = useState(false);
  const [jobs, setJobs] = useState<Job[]>([]);
  const [history, setHistory] = useState<{ name: string; status: string }[]>([]);
  const [pinEntry, setPinEntry] = useState("");
  const [pinError, setPinError] = useState("");
  const [lockMsg, setLockMsg] = useState("");
  const [field, setField] = useState("");
  const [loginError, setLoginError] = useState("");

  useEffect(() => {
    const mq = window.matchMedia("(prefers-color-scheme: dark)");
    const apply = () => setSystemDark(mq.matches);
    apply();
    mq.addEventListener("change", apply);
    return () => mq.removeEventListener("change", apply);
  }, []);

  const resume = useRef<Record<number, number>>({});
  const seenJobs = useRef(new Set<string>());
  useEffect(() => {
    const timer = window.setInterval(() => {
      setJobs((list) => {
        const next: Job[] = [];
        const done: { id: string; name: string; status: string }[] = [];
        for (const job of list) {
          if (job.status !== "running") {
            if (!seenJobs.current.has(job.id)) done.push({ id: job.id, name: job.name, status: job.status });
            continue;
          }
          const progress = Math.min(1, job.progress + 0.18);
          if (progress >= 1) done.push({ id: job.id, name: job.name, status: "done" });
          else next.push({ ...job, progress });
        }
        if (done.length) {
          done.forEach((j) => seenJobs.current.add(j.id));
          setHistory((h) => [...done.map((j) => ({ name: j.name, status: j.status })), ...h].slice(0, 20));
        }
        if (next.length === list.length && next.every((job, i) => job === list[i])) return list;
        return next;
      });
    }, 400);
    return () => window.clearInterval(timer);
  }, []);

  const dark = mode === "light" ? false : mode === "dark" ? true : systemDark;
  const pal = { ...basePalette(dark), ...overrides };
  const style = {
    "--tg-bg": pal.background,
    "--tg-surface": pal.surface,
    "--tg-text": pal.text,
    "--tg-primary": pal.primary,
    "--tg-secondary": pal.secondary,
    "--tg-accent": pal.accent,
    "--tg-icon": pal.icon,
    "--tg-button": pal.button,
    "--tg-on-button": pal.onButton,
    "--tg-nav": pal.nav,
    "--tg-search": pal.search,
  } as CSSProperties;

  const visible = CHANNELS.filter((c) => !hidden.some((h) => h.id === c.id)).filter((c) => {
    const q = filter.trim().toLowerCase();
    return !q || c.title.toLowerCase().includes(q) || c.user.toLowerCase().includes(q);
  });

  function unlock() {
    setLockMsg("");
    if (pinOn) {
      if (pinEntry.length < 4) {
        setLockMsg("Enter your PIN, then tap OK.");
        return;
      }
      if (pinEntry !== pin) {
        setPinError("Wrong PIN");
        setPinEntry("");
        return;
      }
    }
    setPinEntry("");
    setPinError("");
    setStage("app");
  }

  function download(item: Media) {
    const name = `${item.title.replace(/\s+/g, "_")}.${item.video ? "mp4" : "jpg"}`;
    setJobs((list) => [{ id: `${item.id}-${Date.now()}`, name, progress: 0.05, status: "running" }, ...list]);
  }

  return (
    <div className="tg-shell" style={style}>
      <div className="tg-phone">
        {stage === "lock" && (
          <Lock pinOn={pinOn} pinEntry={pinEntry} setPinEntry={setPinEntry} pinError={pinError} message={lockMsg} onUnlock={unlock} />
        )}
        {stage !== "lock" && stage !== "app" && (
          <Login stage={stage} field={field} setField={setField} error={loginError} setStage={setStage} setError={setLoginError} />
        )}
        {stage === "app" && !channel && (
          <>
            <div className="min-h-0 flex-1 overflow-y-auto px-4 pb-4 pt-5">
              {tab === "channels" && (
                <Channels
                  items={visible}
                  filter={filter}
                  setFilter={setFilter}
                  grid={grid}
                  tag={tag}
                  onOpen={setChannel}
                  onHold={setHeld}
                  onRefresh={() => setFilter("")}
                />
              )}
              {tab === "link" && (
                <OpenLink
                  link={link}
                  setLink={setLink}
                  error={linkError}
                  onSearch={() => {
                    const raw = link.trim();
                    const name = (raw.split("/").pop() ?? raw).split("?")[0].replace(/^@/, "");
                    const found = CHANNELS.find((c) => c.user === name || c.title.toLowerCase() === name.toLowerCase());
                    if (!name || name.length < 4) setLinkError("Invalid channel link");
                    else if (!found) setLinkError("You are not a member of this channel. Join it in Telegram first.");
                    else {
                      setLinkError("");
                      setChannel(found);
                    }
                  }}
                />
              )}
              {tab === "settings" && (
                <Settings
                  page={page}
                  setPage={setPage}
                  tag={tag}
                  setTag={setTag}
                  preview={preview}
                  setPreview={setPreview}
                  crop={crop}
                  setCrop={setCrop}
                  grid={grid}
                  setGrid={setGrid}
                  mode={mode}
                  setMode={setMode}
                  lang={lang}
                  setLang={setLang}
                  pal={pal}
                  setOverrides={setOverrides}
                  hidden={hidden}
                  unhide={(id) => setHidden((h) => h.filter((x) => x.id !== id))}
                  pinOn={pinOn}
                  setPinOn={setPinOn}
                  pin={pin}
                  setPin={setPin}
                  bioOn={bioOn}
                  setBioOn={setBioOn}
                  bgSec={bgSec}
                  setBgSec={setBgSec}
                  cap={cap}
                  setCap={setCap}
                  cacheNote={cacheNote}
                  setCacheNote={setCacheNote}
                  folder={folder}
                  setAskFolder={setAskFolder}
                  jobs={jobs}
                  setJobs={setJobs}
                  history={history}
                  clearHistory={() => setHistory([])}
                  onLogout={() => {
                    setStage("phone");
                    setField("");
                    setChannel(null);
                    setPage("root");
                  }}
                  onLock={() => {
                    setStage("lock");
                    setPinEntry("");
                    setPinError("");
                    setLockMsg("");
                  }}
                />
              )}
            </div>
            <nav className="glass sticky bottom-0 flex border-x-0 border-b-0" style={{ borderRadius: 0 }}>
              <NavButton on={tab === "channels"} label={tr(lang, "navChannels")} icon={<List size={18} />} onClick={() => setTab("channels")} />
              <NavButton on={tab === "link"} label={tr(lang, "navLink")} icon={<Link2 size={18} />} onClick={() => setTab("link")} />
              <NavButton on={tab === "settings"} label={tr(lang, "navSettings")} icon={<SettingsIcon size={18} />} onClick={() => { setTab("settings"); setPage("root"); }} />
            </nav>
            {(held || channelInfo || copied) && (
              <div className="absolute inset-0 z-50 flex items-end bg-black/45 px-3 pb-6" onClick={() => { setHeld(null); setChannelInfo(null); setCopied(""); }}>
                <div className="glass max-h-[80%] w-full overflow-y-auto rounded-3xl p-4" onClick={(e) => e.stopPropagation()}>
                  {copied && !held && !channelInfo && <p className="text-sm">Link copied</p>}
                  {held && (
                    <>
                      <p className="font-medium">{held.title}</p>
                      <p className="text-sm" style={{ color: "var(--tg-secondary)" }}>{held.user ? `@${held.user}` : "Private channel"} · {held.members}</p>
                      <div className="mt-3 flex flex-col">
                        <button type="button" className="flex min-h-11 items-center gap-3 text-left" onClick={() => { setChannel(held); setHeld(null); }}>Open</button>
                        <button type="button" className="flex min-h-11 items-center gap-3 text-left" onClick={() => { setChannelInfo(held); setHeld(null); }}><Info size={16} /> Channel info</button>
                        {held.user && (
                          <button
                            type="button"
                            className="flex min-h-11 items-center gap-3 text-left"
                            onClick={() => {
                              const url = `https://t.me/${held.user}`;
                              void navigator.clipboard?.writeText(url);
                              setCopied(url);
                              setHeld(null);
                              window.setTimeout(() => setCopied(""), 1400);
                            }}
                          >
                            <Link2 size={16} /> Copy link
                          </button>
                        )}
                        <button
                          type="button"
                          className="flex min-h-11 items-center gap-3 text-left"
                          style={{ color: "var(--tg-accent)" }}
                          onClick={() => {
                            const picked = held;
                            setHidden((h) => [{ id: picked.id, title: picked.title }, ...h.filter((x) => x.id !== picked.id)]);
                            setHeld(null);
                          }}
                        >
                          <EyeOff size={16} /> Hide
                        </button>
                      </div>
                    </>
                  )}
                  {channelInfo && (
                    <>
                      <p className="text-xs" style={{ color: "var(--tg-secondary)" }}>Channel info</p>
                      <p className="mt-1 text-lg font-medium">{channelInfo.title}</p>
                      <p className="mt-2 text-sm">{channelInfo.user ? `@${channelInfo.user}` : "Private channel"}</p>
                      <p className="text-sm" style={{ color: "var(--tg-secondary)" }}>{channelInfo.members} members</p>
                      <p className="mt-3 text-sm" style={{ color: "var(--tg-secondary)" }}>Hide only removes it from this list. Your Telegram membership stays the same.</p>
                      <button type="button" className="tg-btn mt-4" onClick={() => { setChannel(channelInfo); setChannelInfo(null); }}>Open channel</button>
                    </>
                  )}
                </div>
              </div>
            )}
          </>
        )}
        {stage === "app" && channel && (
          <ChannelView
            channel={channel}
            query={query}
            setQuery={setQuery}
            preview={preview}
            crop={crop}
            viewer={viewer}
            setViewer={setViewer}
            onBack={() => {
              setChannel(null);
              setViewer(null);
            }}
            onDownload={download}
            resume={resume}
          />
        )}
        {covered && (
          <div className="absolute inset-0 z-30 flex flex-col items-center justify-center gap-3" style={{ background: pal.background }}>
            <Mark />
            <p className="font-[family-name:var(--font-display)] text-2xl">Talegram Stream</p>
            <p style={{ color: pal.secondary }}>Content hidden</p>
            <button className="tg-btn mt-4 max-w-48" onClick={() => setCovered(false)}>Return</button>
          </div>
        )}
        {askFolder && (
          <FolderSheet
            onClose={() => setAskFolder(false)}
            onPick={(name) => {
              setFolder(name);
              setAskFolder(false);
            }}
          />
        )}
        {bgSec && stage === "app" && !covered && (
          <button
            className="absolute right-3 top-3 z-20 rounded-full px-3 py-1 text-xs"
            style={{ background: pal.surface, color: pal.secondary }}
            onClick={() => setCovered(true)}
          >
            Preview background cover
          </button>
        )}
      </div>
    </div>
  );
}

function Mark() {
  return (
    <div className="glass grid size-20 place-items-center rounded-full">
      <svg viewBox="0 0 64 64" className="size-12" aria-hidden="true">
        <path className="mark-arc" d="M43.6 18.2 A18 18 0 1 0 43.6 45.8" fill="none" stroke="var(--tg-primary)" strokeWidth="5" strokeLinecap="round" pathLength="100" />
        <path className="mark-play" d="M26.5 23.7 L26.5 40.3 L41.7 32 Z" fill="var(--tg-accent)" />
      </svg>
    </div>
  );
}

function SearchField({
  value,
  onChange,
  placeholder,
  onEnter,
  className = "",
}: {
  value: string;
  onChange: (v: string) => void;
  placeholder: string;
  onEnter?: () => void;
  className?: string;
}) {
  return (
    <div className={`relative ${className}`}>
      <Search size={18} className="pointer-events-none absolute left-4 top-1/2 z-10 -translate-y-1/2" style={{ color: "var(--tg-primary)" }} />
      <input
        className="tg-field"
        style={{ paddingLeft: 46 }}
        value={value}
        placeholder={placeholder}
        onChange={(e) => onChange(e.target.value)}
        onKeyDown={(e) => e.key === "Enter" && onEnter?.()}
      />
    </div>
  );
}

function Lock({
  pinOn,
  pinEntry,
  setPinEntry,
  pinError,
  message,
  onUnlock,
}: {
  pinOn: boolean;
  pinEntry: string;
  setPinEntry: (v: string) => void;
  pinError: string;
  message: string;
  onUnlock: () => void;
}) {
  return (
    <div className="flex min-h-0 flex-1 flex-col items-center justify-center px-8 text-center">
      <div className="motion-safe:animate-pulse">
        <Mark />
      </div>
      <h1 className="mt-6 font-[family-name:var(--font-display)] text-4xl tracking-tight">Talegram Stream</h1>
      <p className="mt-2 text-sm" style={{ color: "var(--tg-secondary)" }}>Develop By Syotyojit Dev Nath Ovi</p>
      {message && <p className="mt-4 text-sm" style={{ color: "var(--tg-accent)" }}>{message}</p>}
      {pinOn ? (
        <div className="mt-6 w-full">
          <PinKeys value={pinEntry} setValue={setPinEntry} error={pinError} onOk={onUnlock} />
        </div>
      ) : (
        <a
          href="?in=1"
          className="tg-btn mt-8"
          onPointerDown={(e) => {
            e.preventDefault();
            const stop = (ev: Event) => {
              ev.preventDefault();
              ev.stopPropagation();
            };
            window.addEventListener("click", stop, true);
            window.addEventListener("pointerup", stop, true);
            window.setTimeout(() => {
              window.removeEventListener("click", stop, true);
              window.removeEventListener("pointerup", stop, true);
            }, 450);
            onUnlock();
          }}
          onClick={(e) => {
            e.preventDefault();
            onUnlock();
          }}
        >
          Unlock
        </a>
      )}
    </div>
  );
}

function PinKeys({ value, setValue, error, onOk }: { value: string; setValue: (v: string) => void; error: string; onOk: () => void }) {
  const keys = ["1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "OK"];
  return (
    <div>
      <p className="tracking-[0.4em]" style={{ color: "var(--tg-primary)" }}>{value ? "●".repeat(value.length) : "••••"}</p>
      {error && <p className="mt-2 text-sm" style={{ color: "var(--tg-accent)" }}>{error}</p>}
      <div className="mt-3 grid grid-cols-3 gap-2">
        {keys.map((k) => (
          <button
            key={k}
            className="h-12 rounded-2xl"
            style={{ color: "var(--tg-text)" }}
            onClick={() => {
              if (k === "⌫") setValue(value.slice(0, -1));
              else if (k === "OK") onOk();
              else if (value.length < 8) setValue(value + k);
            }}
          >
            {k}
          </button>
        ))}
      </div>
    </div>
  );
}

function Login({
  stage,
  field,
  setField,
  error,
  setStage,
  setError,
}: {
  stage: Stage;
  field: string;
  setField: (v: string) => void;
  error: string;
  setStage: (s: Stage) => void;
  setError: (v: string) => void;
}) {
  const title = stage === "creds" ? "Telegram API" : stage === "phone" ? "Phone number" : stage === "code" ? "Login code" : "Two-step password";
  return (
    <div className="flex flex-1 flex-col justify-center px-6">
      <h1 className="font-[family-name:var(--font-display)] text-3xl">{title}</h1>
      {stage === "creds" && (
        <p className="mt-2 text-sm" style={{ color: "var(--tg-secondary)" }}>
          api_id and api_hash stay encrypted on the phone. This review does not send them anywhere.
        </p>
      )}
      <input className="tg-field mt-5" value={field} onChange={(e) => setField(e.target.value)} placeholder={title} />
      <button
        className="tg-btn mt-4"
        disabled={!field.trim()}
        onClick={() => {
          setError("");
          if (stage === "creds") setStage("phone");
          else if (stage === "phone") setStage("code");
          else if (stage === "code") setStage("password");
          else setStage("app");
          setField("");
        }}
      >
        Continue
      </button>
      {stage === "phone" && (
        <button className="mt-3 text-sm" style={{ color: "var(--tg-secondary)" }} onClick={() => setStage("creds")}>
          Enter API credentials
        </button>
      )}
      {error && <p className="mt-3 text-sm" style={{ color: "var(--tg-accent)" }}>{error}</p>}
    </div>
  );
}

let lastTap = 0;
function onceTap(run: () => void) {
  return (e: SyntheticEvent) => {
    e.preventDefault();
    const now = Date.now();
    if (now - lastTap < 350) return;
    lastTap = now;
    run();
  };
}

function NavButton({ on, label, icon, onClick }: { on: boolean; label: string; icon: ReactNode; onClick: () => void }) {
  const at = useRef(0);
  function go(e: SyntheticEvent) {
    e.preventDefault();
    const now = Date.now();
    if (now - at.current < 350) return;
    at.current = now;
    onClick();
  }
  return (
    <button type="button" className="nav-btn" data-on={on} onPointerUp={go} onClick={go}>
      {icon}
      {label}
    </button>
  );
}

function Channels({
  items,
  filter,
  setFilter,
  grid,
  tag,
  onOpen,
  onHold,
  onRefresh,
}: {
  items: Channel[];
  filter: string;
  setFilter: (v: string) => void;
  grid: boolean;
  tag: number;
  onOpen: (c: Channel) => void;
  onHold: (c: Channel) => void;
  onRefresh: () => void;
}) {
  const press = useRef({ x: 0, y: 0, timer: 0, held: false, moved: false });
  return (
    <div>
      <div className="mb-3 flex items-center justify-between">
        <h1 className="font-[family-name:var(--font-display)] text-3xl">My Channels</h1>
        <button aria-label="Refresh" onClick={onRefresh}><RefreshCw size={18} /></button>
      </div>
      <SearchField value={filter} onChange={setFilter} placeholder="Filter channels" />
      <p className="mt-2 px-1 text-xs" style={{ color: "var(--tg-secondary)" }}>Press and hold a channel for options.</p>
      <div className={grid ? "mt-4 grid grid-cols-2 gap-3" : "mt-4 flex flex-col gap-3"}>
        {items.map((c) => (
          <article key={c.id} className="glass overflow-hidden rounded-3xl">
            <button
              type="button"
              className="flex w-full items-center gap-3 p-3 text-left select-none"
              onPointerDown={(e) => {
                press.current.x = e.clientX;
                press.current.y = e.clientY;
                press.current.held = false;
                press.current.moved = false;
                window.clearTimeout(press.current.timer);
                press.current.timer = window.setTimeout(() => {
                  press.current.held = true;
                  onHold(c);
                }, 420);
              }}
              onPointerMove={(e) => {
                if (Math.hypot(e.clientX - press.current.x, e.clientY - press.current.y) > 12) {
                  press.current.moved = true;
                  window.clearTimeout(press.current.timer);
                }
              }}
              onPointerUp={(e) => {
                window.clearTimeout(press.current.timer);
                if (press.current.held || press.current.moved) return;
                e.preventDefault();
                const stop = (ev: Event) => {
                  ev.preventDefault();
                  ev.stopPropagation();
                };
                window.addEventListener("click", stop, true);
                window.setTimeout(() => window.removeEventListener("click", stop, true), 400);
                onOpen(c);
              }}
              onPointerCancel={() => window.clearTimeout(press.current.timer)}
              onContextMenu={(e) => {
                e.preventDefault();
                press.current.held = true;
                onHold(c);
              }}
              onClick={() => {
                if (press.current.held || press.current.moved) {
                  press.current.held = false;
                  return;
                }
                onOpen(c);
              }}
            >
              <span className="grid size-11 shrink-0 place-items-center rounded-full" style={{ background: "var(--tg-bg)", color: "var(--tg-primary)" }}>
                {c.title.slice(0, 1)}
              </span>
              <span className="min-w-0 flex-1">
                <span className="block truncate font-medium" style={{ fontSize: `${16 * tag}px` }}>{c.title}</span>
                <span className="block truncate" style={{ color: "var(--tg-secondary)", fontSize: `${12 * tag}px` }}>
                  {c.user ? `@${c.user}` : "Private channel"} · {c.members}
                </span>
              </span>
            </button>
          </article>
        ))}
      </div>
      {items.length === 0 && <p className="mt-8 text-sm" style={{ color: "var(--tg-secondary)" }}>No channels to show</p>}
    </div>
  );
}

function OpenLink({ link, setLink, error, onSearch }: { link: string; setLink: (v: string) => void; error: string; onSearch: () => void }) {
  return (
    <div className="flex min-h-[70dvh] flex-col items-center justify-center text-center">
      <h1 className="font-[family-name:var(--font-display)] text-4xl">Talegram Stream</h1>
      <SearchField className="mt-5" value={link} onChange={setLink} placeholder="Channel link or @username" onEnter={onSearch} />
      <button className="tg-btn mt-3" onClick={onSearch}>Search</button>
      {error && <p className="mt-3 text-sm" style={{ color: "var(--tg-accent)" }}>{error}</p>}
    </div>
  );
}

function ChannelView({
  channel,
  query,
  setQuery,
  preview,
  crop,
  viewer,
  setViewer,
  onBack,
  onDownload,
  resume,
}: {
  channel: Channel;
  query: string;
  setQuery: (v: string) => void;
  preview: number;
  crop: boolean;
  viewer: { index: number; video: boolean } | null;
  setViewer: (v: { index: number; video: boolean } | null) => void;
  onBack: () => void;
  onDownload: (m: Media) => void;
  resume: { current: Record<number, number> };
}) {
  const [kind, setKind] = useState<"video" | "photo">("video");
  const [applied, setApplied] = useState("");
  const [menu, setMenu] = useState<Media | null>(null);
  const all = useMemo(() => mediaFor(channel.id), [channel.id]);
  const items = all.filter((m) => (kind === "video" ? m.video : !m.video) && (!applied || m.title.toLowerCase().includes(applied.toLowerCase())));
  const cols = preview === 0 ? 4 : preview === 2 ? 2 : 3;
  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <div className="flex items-center gap-2 px-2 pt-3">
        <button type="button" aria-label="Back" className="grid size-10 shrink-0 place-items-center rounded-2xl" style={{ background: "color-mix(in srgb, var(--tg-primary) 16%, transparent)", color: "var(--tg-primary)" }} onClick={onBack}>
          <ChevronLeft size={18} />
        </button>
        <h1 className="truncate font-medium">{channel.title}</h1>
      </div>
      <div className="mode-seg mx-4 mt-2">
        <button type="button" data-on={kind === "video"} aria-pressed={kind === "video"} onClick={() => { setKind("video"); setViewer(null); }}>Video</button>
        <button type="button" data-on={kind === "photo"} aria-pressed={kind === "photo"} onClick={() => { setKind("photo"); setViewer(null); }}>Photo</button>
      </div>
      <div className="px-4 py-2">
        <SearchField value={query} onChange={setQuery} placeholder="Search captions" onEnter={() => setApplied(query.trim())} />
      </div>
      <div className="grid min-h-0 flex-1 content-start gap-1 overflow-y-auto px-2 pb-6" style={{ gridTemplateColumns: `repeat(${cols}, minmax(0, 1fr))` }}>
        {items.map((m, i) => (
          <button
            key={m.id}
            className="media-tile"
            style={{ aspectRatio: crop ? "1" : "1.3", background: `linear-gradient(160deg, hsl(${m.hue} 42% 28%), hsl(${(m.hue + 40) % 360} 30% 12%))` }}
            onClick={() => setViewer({ index: i, video: m.video })}
            onContextMenu={(e) => {
              e.preventDefault();
              setMenu(m);
            }}
          >
            {m.video ? (
              <span className="absolute bottom-1 left-1 rounded bg-black/60 px-1 text-[10px] text-white">▶ {m.dur} · {m.size}</span>
            ) : (
              <span className="absolute bottom-1 left-1 rounded bg-black/50 px-1 text-[10px] text-white">{m.title}</span>
            )}
          </button>
        ))}
      </div>
      {items.length === 0 && <p className="px-4 text-sm" style={{ color: "var(--tg-secondary)" }}>Nothing found</p>}
      {menu && (
        <div className="absolute inset-0 z-40 grid place-items-end bg-black/40" onClick={() => setMenu(null)}>
          <div className="glass w-full rounded-t-3xl p-5" onClick={(e) => e.stopPropagation()}>
            <p className="font-medium">{menu.title}</p>
            <button className="tg-btn mt-4" onClick={() => { onDownload(menu); setMenu(null); }}>Download</button>
          </div>
        </div>
      )}
      {viewer?.video && (
        <Player items={items} start={viewer.index} onClose={() => setViewer(null)} onDownload={onDownload} resume={resume} />
      )}
      {viewer && !viewer.video && <PhotoViewer items={items} start={viewer.index} onClose={() => setViewer(null)} onDownload={onDownload} />}
    </div>
  );
}

function parseDur(dur: string) {
  const [m, s] = dur.split(":");
  return (Number(m) || 0) * 60 + (Number(s) || 0);
}

function fmtClock(sec: number) {
  const s = Math.max(0, Math.floor(sec));
  return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, "0")}`;
}

function Player({
  items,
  start,
  onClose,
  onDownload,
  resume,
}: {
  items: Media[];
  start: number;
  onClose: () => void;
  onDownload: (m: Media) => void;
  resume: { current: Record<number, number> };
}) {
  const [index, setIndex] = useState(start);
  const [show, setShow] = useState(true);
  const [note, setNote] = useState("");
  const [playing, setPlaying] = useState(true);
  const [speed, setSpeed] = useState(1);
  const [orient, setOrient] = useState<"auto" | "landscape" | "portrait">("auto");
  const [pos, setPos] = useState(0);
  const [flash, setFlash] = useState<"" | "left" | "right">("");
  const [dragY, setDragY] = useState(0);
  const origin = useRef({ x: 0, y: 0, active: false });
  const drag = useRef({ mode: 0 as 0 | 1 | 2, base: 0 });
  const lastTap = useRef(0);
  const box = useRef<HTMLDivElement>(null);
  const posRef = useRef(0);
  const item = items[index];
  const total = Math.max(1, item ? parseDur(item.dur) : 1);

  useEffect(() => {
    if (!item) return;
    const saved = resume.current[item.id] ?? 0;
    const length = Math.max(1, parseDur(item.dur));
    const startAt = saved > 3 ? Math.min(saved, length - 0.4) : 0;
    posRef.current = startAt;
    setPos(startAt);
    setPlaying(true);
    setNote(saved > 3 ? "Resumed" : "");
    // Restore only when the clip changes. Position updates must not re-enter this.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [item?.id]);

  useEffect(() => {
    if (!playing || !item) return;
    const id = window.setInterval(() => {
      const next = posRef.current + 0.2 * speed;
      if (next >= total) {
        resume.current[item.id] = 0;
        posRef.current = 0;
        setPos(0);
        if (index < items.length - 1) setIndex(index + 1);
        else setPlaying(false);
        return;
      }
      posRef.current = next;
      resume.current[item.id] = next;
      setPos(next);
    }, 200);
    return () => window.clearInterval(id);
  }, [playing, index, speed, item, total, resume]);

  function commit(next: number) {
    const clamped = Math.min(total, Math.max(0, next));
    posRef.current = clamped;
    if (item) resume.current[item.id] = clamped;
    setPos(clamped);
  }

  function go(dir: number) {
    setDragY(0);
    setIndex((i) => {
      const next = i + dir;
      return next < 0 || next >= items.length ? i : next;
    });
  }

  if (!item) return null;
  const frame =
    orient === "portrait" ? "h-[78%] w-[46%]" : orient === "landscape" ? "aspect-video w-full" : "h-[62%] w-full";
  const orientLabel = orient === "landscape" ? "Landscape" : orient === "portrait" ? "Portrait" : "Auto";

  return (
    <div
      ref={box}
      className="absolute inset-0 z-30 touch-none overflow-hidden bg-black text-white"
      onPointerDown={(e) => {
        if ((e.target as HTMLElement).closest("button, input, a")) return;
        box.current?.setPointerCapture(e.pointerId);
        origin.current = { x: e.clientX, y: e.clientY, active: true };
        drag.current = { mode: 0, base: posRef.current };
        setDragY(0);
      }}
      onPointerMove={(e) => {
        if (!origin.current.active) return;
        const dx = e.clientX - origin.current.x;
        const dy = e.clientY - origin.current.y;
        if (drag.current.mode === 0 && (Math.abs(dx) > 10 || Math.abs(dy) > 10)) {
          drag.current.mode = Math.abs(dy) > Math.abs(dx) ? 1 : 2;
        }
        if (drag.current.mode === 1) setDragY(dy);
        if (drag.current.mode === 2) {
          const w = box.current?.clientWidth || 1;
          commit(drag.current.base + (dx / w) * total);
        }
      }}
      onPointerUp={(e) => {
        if (!origin.current.active) return;
        origin.current.active = false;
        const dx = e.clientX - origin.current.x;
        const dy = e.clientY - origin.current.y;
        const mode = drag.current.mode;
        setDragY(0);
        if (mode === 1) {
          if (dy < -36) go(1);
          else if (dy > 36) go(-1);
          return;
        }
        if (mode === 2) return;
        if (Math.abs(dx) > 8 || Math.abs(dy) > 8) return;
        const rect = box.current?.getBoundingClientRect();
        if (rect) {
          const y = e.clientY - rect.top;
          const x = e.clientX - rect.left;
          if (y < 96 || y > rect.height - 170 || x > rect.width - 76) {
            setShow(true);
            return;
          }
        }
        const now = Date.now();
        if (now - lastTap.current < 280) {
          lastTap.current = 0;
          const left = rect ? e.clientX < rect.left + rect.width / 2 : true;
          commit(posRef.current + (left ? -10 : 10));
          setFlash(left ? "left" : "right");
          window.setTimeout(() => setFlash(""), 650);
          setShow(true);
        } else {
          lastTap.current = now;
          setShow((s) => !s);
        }
      }}
      onPointerCancel={() => {
        origin.current.active = false;
        setDragY(0);
      }}
    >
      <div
        className="absolute inset-0 flex items-center justify-center"
      >
        <div
          className={frame}
          style={{
            background: `linear-gradient(180deg, hsl(${item.hue} 40% 32%), #05060a)`,
            transform: `translateY(${dragY * 0.45}px)`,
          }}
        />
      </div>
      {flash && (
        <div className={`pointer-events-none absolute inset-y-0 flex w-1/2 items-center justify-center bg-white/10 text-lg ${flash === "left" ? "left-0" : "right-0"}`}>
          {flash === "left" ? "−10s" : "+10s"}
        </div>
      )}
      <div className="absolute right-2 top-1/2 z-20 flex -translate-y-1/2 flex-col gap-2 touch-manipulation" onPointerDown={(e) => e.stopPropagation()}>
        <button type="button" aria-label="Next video" className="player-hit rounded-full bg-black/60 text-white" disabled={index >= items.length - 1} onClick={() => go(1)}>
          <ChevronUp size={22} />
        </button>
        <button type="button" aria-label="Previous video" className="player-hit rounded-full bg-black/60 text-white" disabled={index <= 0} onClick={() => go(-1)}>
          <ChevronDown size={22} />
        </button>
      </div>
      {show && (
        <>
          <div className="absolute inset-x-0 top-0 z-10 flex items-center gap-1 bg-black/40 p-2 touch-manipulation" onPointerDown={(e) => e.stopPropagation()}>
            <button type="button" aria-label="Close" className="player-hit" onClick={onClose}><X /></button>
            <span className="text-sm">{index + 1}/{items.length}</span>
            <span className="ml-auto" />
            <button
              type="button"
              aria-label={`Speed ${speed}x`}
              className="player-hit px-2 text-sm"
              style={{ color: "var(--tg-primary)" }}
              onClick={() => setSpeed((s) => (s === 1 ? 1.5 : s === 1.5 ? 2 : 1))}
            >
              {speed}x
            </button>
            <button
              type="button"
              aria-label={`Orientation ${orientLabel}`}
              className="player-hit"
              onClick={() => setOrient((o) => (o === "auto" ? "landscape" : o === "landscape" ? "portrait" : "auto"))}
            >
              <RotateCw size={18} />
            </button>
            <button type="button" aria-label="Download" className="player-hit" onClick={() => { onDownload(item); setNote("Download started"); }}><Download size={18} /></button>
          </div>
          <div className="pointer-events-none absolute left-1/2 top-16 z-10 -translate-x-1/2 rounded-full bg-black/50 px-3 py-1 text-xs">{orientLabel}</div>
          <div className="absolute inset-x-0 bottom-0 z-10 bg-black/70 p-4 touch-manipulation" onPointerDown={(e) => e.stopPropagation()}>
            <p className="text-sm">{item.title}</p>
            <p className="text-xs" style={{ color: "var(--tg-secondary)" }}>Swipe up for next, or tap the arrows. Drag sideways to seek.</p>
            {note && <p className="text-xs" style={{ color: "var(--tg-primary)" }}>{note}</p>}
            <div className="mt-2 flex items-center gap-3">
              <button type="button" aria-label={playing ? "Pause" : "Play"} className="player-hit" onClick={() => setPlaying((p) => !p)}>{playing ? "❚❚" : "▶"}</button>
              <input
                aria-label="Seek"
                className="w-full"
                type="range"
                min={0}
                max={1000}
                value={Math.round((pos / total) * 1000)}
                onChange={(e) => commit((Number(e.target.value) / 1000) * total)}
              />
              <span className="text-xs tabular-nums">{fmtClock(pos)}/{fmtClock(total)}</span>
            </div>
          </div>
        </>
      )}
    </div>
  );
}

function PhotoViewer({ items, start, onClose, onDownload }: { items: Media[]; start: number; onClose: () => void; onDownload: (m: Media) => void }) {
  const [index, setIndex] = useState(start);
  const [zoom, setZoom] = useState(1);
  const [note, setNote] = useState("");
  const [dragX, setDragX] = useState(0);
  const origin = useRef({ x: 0, y: 0, active: false });
  const mode = useRef(0);
  const lastTap = useRef(0);
  const box = useRef<HTMLDivElement>(null);
  const item = items[index];

  function go(dir: number) {
    setDragX(0);
    setZoom(1);
    setIndex((i) => {
      const next = i + dir;
      return next < 0 || next >= items.length ? i : next;
    });
  }

  if (!item) return null;
  return (
    <div
      ref={box}
      className="absolute inset-0 z-30 touch-none overflow-hidden bg-black text-white"
      onPointerDown={(e) => {
        if ((e.target as HTMLElement).closest("button, a")) return;
        box.current?.setPointerCapture(e.pointerId);
        origin.current = { x: e.clientX, y: e.clientY, active: true };
        mode.current = 0;
        setDragX(0);
      }}
      onPointerMove={(e) => {
        if (!origin.current.active || zoom !== 1) return;
        const dx = e.clientX - origin.current.x;
        const dy = e.clientY - origin.current.y;
        if (mode.current === 0 && (Math.abs(dx) > 10 || Math.abs(dy) > 10)) {
          mode.current = Math.abs(dx) > Math.abs(dy) ? 2 : 1;
        }
        if (mode.current === 2) setDragX(dx);
      }}
      onPointerUp={(e) => {
        if (!origin.current.active) return;
        origin.current.active = false;
        const dx = e.clientX - origin.current.x;
        const dy = e.clientY - origin.current.y;
        const used = mode.current;
        mode.current = 0;
        setDragX(0);
        if (zoom === 1 && used === 2) {
          if (dx < -36) go(1);
          else if (dx > 36) go(-1);
          return;
        }
        if (zoom === 1 && used === 1) {
          if (dy < -36) go(1);
          else if (dy > 36) go(-1);
          return;
        }
        if (Math.abs(dx) > 8 || Math.abs(dy) > 8) return;
        const now = Date.now();
        if (now - lastTap.current < 280) {
          setZoom((z) => (z > 1 ? 1 : 2.4));
          lastTap.current = 0;
        } else lastTap.current = now;
      }}
      onPointerCancel={() => {
        origin.current.active = false;
        setDragX(0);
      }}
    >
      <div
        className="absolute inset-x-0 top-[11%] h-[78%] origin-center"
        style={{
          background: `linear-gradient(165deg, hsl(${item.hue} 38% 46%), hsl(${(item.hue + 36) % 360} 28% 14%))`,
          transform: `translateX(${dragX}px) scale(${zoom})`,
        }}
      />
      <div className="absolute left-2 top-1/2 z-20 -translate-y-1/2 touch-manipulation" onPointerDown={(e) => e.stopPropagation()}>
        <button type="button" aria-label="Previous photo" className="player-hit rounded-full bg-black/60" disabled={index <= 0} onClick={() => go(-1)}>
          <ChevronLeft size={22} />
        </button>
      </div>
      <div className="absolute right-2 top-1/2 z-20 -translate-y-1/2 touch-manipulation" onPointerDown={(e) => e.stopPropagation()}>
        <button type="button" aria-label="Next photo" className="player-hit rounded-full bg-black/60" disabled={index >= items.length - 1} onClick={() => go(1)}>
          <ChevronRight size={22} />
        </button>
      </div>
      <div className="absolute inset-x-0 top-0 z-10 flex items-center gap-1 bg-black/40 p-2 touch-manipulation" onPointerDown={(e) => e.stopPropagation()}>
        <button type="button" aria-label="Close" className="player-hit" onClick={onClose}><X /></button>
        <span className="text-sm">{index + 1}/{items.length}</span>
        <span className="ml-auto" />
        <button type="button" aria-label={zoom > 1 ? "Zoom out" : "Zoom in"} className="player-hit text-sm" onClick={() => setZoom((z) => (z > 1 ? 1 : 2.4))}>{zoom > 1 ? "1×" : "2×"}</button>
        <button type="button" aria-label="Download" className="player-hit" onClick={() => { onDownload(item); setNote("Download started"); }}><Download size={18} /></button>
      </div>
      <div className="absolute inset-x-0 bottom-0 z-10 bg-black/55 p-4 touch-manipulation" onPointerDown={(e) => e.stopPropagation()}>
        <p className="text-sm">{item.title}</p>
        <p className="text-xs" style={{ color: "var(--tg-secondary)" }}>Swipe sideways or tap the arrows. Double-tap to zoom.</p>
        {note && <p className="text-xs" style={{ color: "var(--tg-primary)" }}>{note}</p>}
      </div>
    </div>
  );
}

function FolderSheet({ onClose, onPick }: { onClose: () => void; onPick: (name: string) => void }) {
  const options = ["Movies / TalegramStream", "Pictures / TalegramStream", "Downloads / TalegramStream"];
  return (
    <div className="absolute inset-0 z-40 grid place-items-end bg-black/45" onClick={onClose}>
      <div className="glass w-full max-w-[440px] rounded-t-3xl p-5" onClick={(e) => e.stopPropagation()}>
        <p className="font-medium">Choose folder</p>
        <p className="mt-1 text-sm" style={{ color: "var(--tg-secondary)" }}>
          On a phone this opens Android’s folder picker. Nothing is saved outside this review.
        </p>
        <div className="mt-3 flex flex-col">
          {options.map((name) => (
            <button key={name} className="py-3 text-left" onClick={() => onPick(name)}>{name}</button>
          ))}
        </div>
      </div>
    </div>
  );
}

function Settings(props: {
  page: Page;
  setPage: (p: Page) => void;
  tag: number;
  setTag: (n: number) => void;
  preview: number;
  setPreview: (n: number) => void;
  crop: boolean;
  setCrop: (v: boolean) => void;
  grid: boolean;
  setGrid: (v: boolean) => void;
  mode: ThemeMode;
  setMode: (m: ThemeMode) => void;
  lang: Lang;
  setLang: (v: Lang) => void;
  pal: Record<ColorKey | "onButton", string>;
  setOverrides: (v: Partial<Record<ColorKey, string>> | ((p: Partial<Record<ColorKey, string>>) => Partial<Record<ColorKey, string>>)) => void;
  hidden: { id: number; title: string }[];
  unhide: (id: number) => void;
  pinOn: boolean;
  setPinOn: (v: boolean) => void;
  pin: string;
  setPin: (v: string) => void;
  bioOn: boolean;
  setBioOn: (v: boolean) => void;
  bgSec: boolean;
  setBgSec: (v: boolean) => void;
  cap: number;
  setCap: (n: number) => void;
  cacheNote: string;
  setCacheNote: (v: string) => void;
  folder: string;
  setAskFolder: (v: boolean) => void;
  jobs: Job[];
  setJobs: (v: Job[] | ((j: Job[]) => Job[])) => void;
  history: { name: string; status: string }[];
  clearHistory: () => void;
  onLogout: () => void;
  onLock: () => void;
}) {
  const [draft, setDraft] = useState("");
  const [pinStep, setPinStep] = useState<"off" | "new" | "confirm">("off");
  const [first, setFirst] = useState("");
  const [confirmOut, setConfirmOut] = useState(false);
  const [confirmClear, setConfirmClear] = useState(false);
  const [pinError, setPinError] = useState("");
  const [paint, setPaint] = useState<ColorKey | null>(null);
  const t = (key: string) => tr(props.lang, key);
  if (props.page !== "root") {
    const titles: Record<Exclude<Page, "root">, string> = {
      account: t("account"),
      storage: t("storage"),
      hidden: t("hidden"),
      security: t("security"),
      appearance: t("appearance"),
      customize: t("customize"),
      language: t("language"),
      downloads: t("downloads"),
      updates: t("updates"),
      about: t("about"),
    };
    return (
      <div>
        <PageHead title={titles[props.page]} onBack={() => props.setPage("root")} />
        {props.page === "account" && <Account />}
        {props.page === "storage" && (
          <section>
            <div className="glass rounded-3xl p-4">
              <p className="text-xs" style={{ color: "var(--tg-secondary)" }}>Cache limit</p>
              <p className="mt-1 text-3xl" style={{ color: "var(--tg-primary)" }}>{props.cap} MB</p>
              <button
                type="button"
                className="mt-3 text-sm"
                style={{ color: "var(--tg-primary)" }}
                onClick={() => {
                  const opts = [100, 200, 500, 1000];
                  props.setCap(opts[(opts.indexOf(props.cap) + 1) % opts.length]);
                }}
              >
                Change limit
              </button>
            </div>
            <p className="mt-3 text-sm" style={{ color: "var(--tg-secondary)" }}>
              Clear cache removes temporary media only. Login and hidden channels stay.
            </p>
            <button className="tg-btn mt-3" onClick={() => setConfirmClear(true)}>Clear cache</button>
            {props.cacheNote && <p className="mt-2 text-sm" style={{ color: "var(--tg-primary)" }}>{props.cacheNote}</p>}
          </section>
        )}
        {props.page === "hidden" && (
          <section>
            <p className="text-sm" style={{ color: "var(--tg-secondary)" }}>This only changes the list in Talegram Stream. Telegram membership stays the same.</p>
            <div className="mt-3 flex flex-col gap-2">
              {props.hidden.length === 0 && <p className="glass rounded-3xl px-4 py-4" style={{ color: "var(--tg-secondary)" }}>No hidden channels</p>}
              {props.hidden.map((h) => (
                <div key={h.id} className="glass flex items-center justify-between rounded-3xl px-3 py-3">
                  <span className="inline-flex items-center gap-3">
                    <span className="grid size-10 place-items-center rounded-2xl" style={{ background: "color-mix(in srgb, var(--tg-primary) 16%, transparent)", color: "var(--tg-primary)" }}><EyeOff size={16} /></span>
                    {h.title}
                  </span>
                  <button type="button" style={{ color: "var(--tg-primary)" }} onClick={() => props.unhide(h.id)}>Unhide</button>
                </div>
              ))}
            </div>
          </section>
        )}
        {props.page === "security" && (
          <section>
            <div className="glass rounded-3xl px-4 py-2">
            <Toggle
              label="PIN lock"
              on={props.pinOn || pinStep !== "off"}
              onChange={(v) => {
                if (v) {
                  setPinError("");
                  setDraft("");
                  setPinStep("new");
                } else {
                  props.setPinOn(false);
                  props.setPin("");
                  setPinStep("off");
                  setDraft("");
                  setPinError("");
                }
              }}
            />
            <Toggle label="Biometric lock" on={props.bioOn} onChange={props.setBioOn} />
            <Toggle label="Background security" on={props.bgSec} onChange={props.setBgSec} />
            </div>
            <p className="mt-3 text-sm" style={{ color: "var(--tg-secondary)" }}>A lock stays off until you turn it on. Biometric does not enable PIN.</p>
            <p className="mt-2 text-sm" style={{ color: "var(--tg-secondary)" }}>When background security is on, the app covers itself in the app switcher. Screenshots still work while the app is open.</p>
            {pinStep !== "off" && (
              <div className="mt-4">
                <p>{pinStep === "new" ? "Set PIN" : "Confirm PIN"}</p>
                <PinKeys
                  value={draft}
                  setValue={setDraft}
                  error={pinError}
                  onOk={() => {
                    if (draft.length < 4) {
                      setPinError("Use 4 to 8 digits.");
                      return;
                    }
                    if (pinStep === "new") {
                      setFirst(draft);
                      setDraft("");
                      setPinStep("confirm");
                      setPinError("");
                    } else if (draft === first) {
                      props.setPin(draft);
                      props.setPinOn(true);
                      setPinStep("off");
                      setDraft("");
                      setPinError("");
                    } else {
                      setPinError("Those PINs do not match.");
                      setDraft("");
                    }
                  }}
                />
              </div>
            )}
            <button type="button" className="glass mt-4 flex min-h-12 w-full items-center justify-center gap-2 rounded-2xl" onClick={props.onLock}><LockIcon size={16} /> Lock now</button>
          </section>
        )}
        {props.page === "appearance" && (
          <section>
            <p className="text-sm" style={{ color: "var(--tg-secondary)" }}>Pick a look. The app fades into it.</p>
            <div className="mt-4 grid grid-cols-3 gap-2">
              {([
                { id: "dark" as const, label: "Dark", icon: Moon, face: "#12151c", ink: "#f4f1ea", bar: "#7ee0c6" },
                { id: "light" as const, label: "Light", icon: Sun, face: "#f7f3ea", ink: "#1c1915", bar: "#0f766e" },
                { id: "system" as const, label: "System", icon: Monitor, face: "linear-gradient(135deg,#12151c 52%,#f7f3ea 52%)", ink: "#c8c2b4", bar: "#e7c36a" },
              ]).map((m) => {
                const Icon = m.icon;
                const selected = props.mode === m.id;
                return (
                  <button key={m.id} type="button" className="mode-card" data-on={selected} aria-pressed={selected} onClick={() => props.setMode(m.id)}>
                    <span className="mode-face" style={{ background: m.face }}>
                      <span className="mode-chip" style={{ background: m.bar }} />
                      <span className="mode-line" style={{ background: m.ink }} />
                      <span className="mode-line short" style={{ background: m.ink }} />
                    </span>
                    <Icon size={16} />
                    <span className="text-xs font-medium">{m.label}</span>
                  </button>
                );
              })}
            </div>
          </section>
        )}
        {props.page === "customize" && (
          <section>
            <div className="glass rounded-3xl p-4">
            <label className="block text-sm">{t("tagSize")} {props.tag.toFixed(2)}</label>
            <input type="range" min={0.85} max={1.35} step={0.05} value={props.tag} onChange={(e) => props.setTag(Number(e.target.value))} className="w-full" />
            <label className="mt-3 block text-sm">{t("previewSize")}</label>
            <input type="range" min={0} max={2} step={1} value={props.preview} onChange={(e) => props.setPreview(Number(e.target.value))} className="w-full" />
            <Toggle label={t("crop")} on={props.crop} onChange={props.setCrop} />
            <div className="mode-seg mt-3">
              <button type="button" data-on={!props.grid} aria-pressed={!props.grid} onClick={() => props.setGrid(false)}><List size={16} /> {t("list")}</button>
              <button type="button" data-on={props.grid} aria-pressed={props.grid} onClick={() => props.setGrid(true)}><LayoutGrid size={16} /> {t("grid")}</button>
            </div>
            <div className="mt-3 flex flex-col gap-2">
            {COLOR_FIELDS.map((f) => (
              <button key={f.key} type="button" className="flex min-h-12 items-center justify-between gap-3 text-left text-sm" onClick={() => setPaint(f.key)}>
                <span className="inline-flex items-center gap-2">
                  <i className="inline-block size-5 rounded-full" style={{ background: props.pal[f.key], boxShadow: "inset 0 0 0 1px color-mix(in srgb, var(--tg-text) 18%, transparent)" }} />
                  {t(f.key)}
                </span>
                <span className="h-8 w-14 rounded-xl" style={{ background: props.pal[f.key], boxShadow: "inset 0 0 0 1px color-mix(in srgb, var(--tg-text) 16%, transparent)" }} />
              </button>
            ))}
            </div>
            <button
              className="tg-btn mt-4"
              onClick={() => {
                props.setOverrides({});
                props.setTag(1);
                props.setPreview(1);
                props.setCrop(true);
                props.setGrid(false);
              }}
            >
              {t("reset")}
            </button>
            </div>
          </section>
        )}
        {props.page === "language" && (
          <section className="flex flex-col gap-2">
            {LANGS.map((item) => {
              const on = props.lang === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  className="glass flex min-h-16 items-center justify-between rounded-3xl px-4 py-3 text-left"
                  style={on ? { boxShadow: "inset 0 0 0 2px var(--tg-primary)" } : undefined}
                  aria-pressed={on}
                  onClick={() => props.setLang(item.id)}
                >
                  <span>
                    <span className="block font-medium">{item.native}</span>
                    <span className="block text-sm" style={{ color: "var(--tg-secondary)" }}>{item.note}</span>
                  </span>
                  <span className="size-3 rounded-full" style={{ background: on ? "var(--tg-primary)" : "transparent", boxShadow: "inset 0 0 0 1px var(--tg-primary)" }} />
                </button>
              );
            })}
          </section>
        )}
        {paint && typeof document !== "undefined" && createPortal(
          <ColorSheet
            label={t(paint)}
            value={toHex(props.pal[paint])}
            hint={t("hexHint")}
            own={t("yourColor")}
            use={t("useColor")}
            onPick={(hex) => props.setOverrides((prev) => ({ ...prev, [paint]: hex }))}
            onClose={() => setPaint(null)}
          />,
          document.querySelector(".tg-phone") ?? document.body,
        )}
        {props.page === "updates" && <UpdatesFeed t={t} />}
        {props.page === "downloads" && (
          <section>
            <div className="glass rounded-3xl p-4">
              <p className="text-xs" style={{ color: "var(--tg-secondary)" }}>Save folder</p>
              <p className="mt-1">{props.folder}</p>
            </div>
            <button className="tg-btn mt-3" onClick={() => props.setAskFolder(true)}>Change folder</button>
            <p className="mt-3 text-sm" style={{ color: "var(--tg-secondary)" }}>No broad storage permission is requested.</p>
            <h3 className="mt-4 text-xs font-medium tracking-wide" style={{ color: "var(--tg-secondary)" }}>In progress</h3>
            {props.jobs.length === 0 && <p className="text-sm" style={{ color: "var(--tg-secondary)" }}>No active downloads</p>}
            {props.jobs.map((j) => (
              <div key={j.id} className="glass mt-2 rounded-2xl p-3">
                <p className="truncate text-sm">{j.name}</p>
                <div className="mt-2 h-1 overflow-hidden rounded" style={{ background: "var(--tg-bg)" }}>
                  <div className="h-full" style={{ width: `${j.progress * 100}%`, background: "var(--tg-primary)" }} />
                </div>
                <button className="mt-2 text-sm" onClick={() => props.setJobs((list) => list.filter((x) => x.id !== j.id))}>Cancel</button>
              </div>
            ))}
            <h3 className="mt-4 font-medium">History</h3>
            {props.history.length === 0 && <p className="text-sm" style={{ color: "var(--tg-secondary)" }}>No finished downloads yet</p>}
            {props.history.map((h, i) => (
              <p key={`${h.name}-${i}`} className="text-sm" style={{ color: "var(--tg-secondary)" }}>{h.status} · {h.name}</p>
            ))}
            {props.history.length > 0 && <button className="mt-2 text-sm" onClick={props.clearHistory}>Clear history</button>}
          </section>
        )}
        {props.page === "about" && (
          <section>
            <div className="glass rounded-3xl p-5 text-center">
              <div className="mx-auto mb-3 w-fit"><Mark /></div>
              <p className="font-[family-name:var(--font-display)] text-2xl">Talegram Stream</p>
              <p className="mt-1 text-sm" style={{ color: "var(--tg-secondary)" }}>Version 1.0.0</p>
              <p className="mt-4">Developed By Syotyojit Dev Nath Ovi</p>
              <p className="mt-1 text-sm" style={{ color: "var(--tg-secondary)" }}>With help from Grok AI, ChatGPT & Claude</p>
              <a className="mt-2 inline-block text-sm underline" style={{ color: "var(--tg-primary)" }} href="https://github.com/syotyojitdevnath-droid" target="_blank" rel="noreferrer">github.com/syotyojitdevnath-droid</a>
            </div>
            <p className="mt-3 text-sm" style={{ color: "var(--tg-secondary)" }}>
              This screen is a layout review with sample channels. The Android app reads your real Telegram account through TDLib. The icon is an original mark; no official logo file was in the source.
            </p>
          </section>
        )}
        {confirmClear && (
          <Confirm
            title="Clear cache?"
            body="Temporary media files will be removed. Your login and settings stay."
            confirm="Clear"
            onCancel={() => setConfirmClear(false)}
            onOk={() => {
              setConfirmClear(false);
              props.setCacheNote("Cache clear requested. Login and settings were kept.");
            }}
          />
        )}
      </div>
    );
  }
  const groups: { title: string; rows: { id: Page; label: string; hint: string; icon: typeof UserRound }[] }[] = [
    {
      title: t("accountGroup"),
      rows: [{ id: "account", label: t("account"), hint: t("accountHint"), icon: UserRound }],
    },
    {
      title: t("privacy"),
      rows: [
        { id: "security", label: t("security"), hint: t("securityHint"), icon: Shield },
        { id: "hidden", label: t("hidden"), hint: t("hiddenHint"), icon: EyeOff },
      ],
    },
    {
      title: t("look"),
      rows: [
        { id: "appearance", label: t("appearance"), hint: t("appearanceHint"), icon: Sun },
        { id: "customize", label: t("customize"), hint: t("customizeHint"), icon: SlidersHorizontal },
        { id: "language", label: t("language"), hint: t("languageHint"), icon: Languages },
      ],
    },
    {
      title: t("files"),
      rows: [
        { id: "storage", label: t("storage"), hint: t("storageHint"), icon: HardDrive },
        { id: "downloads", label: t("downloads"), hint: t("downloadsHint"), icon: Download },
      ],
    },
    {
      title: t("aboutGroup"),
      rows: [{ id: "about", label: t("about"), hint: t("aboutHint"), icon: Info }],
    },
    {
      title: t("updates"),
      rows: [{ id: "updates", label: t("updates"), hint: t("updatesHint"), icon: Rss }],
    },
  ];
  return (
    <div>
      <h1 className="font-[family-name:var(--font-display)] text-3xl">{t("settings")}</h1>
      {groups.map((group) => (
        <section key={group.title} className="mt-5">
          <p className="mb-2 px-1 text-xs font-medium tracking-wide" style={{ color: "var(--tg-secondary)" }}>{group.title}</p>
          <div className="glass overflow-hidden rounded-3xl">
            {group.rows.map((row, index) => {
              const Icon = row.icon;
              return (
                <button
                  key={row.id}
                  type="button"
                  className="flex w-full items-center gap-3 px-3 py-3 text-left"
                  style={index ? { borderTop: "1px solid color-mix(in srgb, var(--tg-text) 10%, transparent)" } : undefined}
                  onPointerUp={onceTap(() => props.setPage(row.id))}
                  onClick={onceTap(() => props.setPage(row.id))}
                >
                  <span className="grid size-10 shrink-0 place-items-center rounded-2xl" style={{ background: "color-mix(in srgb, var(--tg-primary) 16%, transparent)", color: "var(--tg-primary)" }}>
                    <Icon size={18} />
                  </span>
                  <span className="min-w-0 flex-1">
                    <span className="block text-sm">{row.label}</span>
                    <span className="block truncate text-xs" style={{ color: "var(--tg-secondary)" }}>{row.hint}</span>
                  </span>
                  <ChevronRight size={16} style={{ color: "var(--tg-secondary)" }} />
                </button>
              );
            })}
          </div>
        </section>
      ))}
      <button type="button" className="mt-5 flex min-h-12 w-full items-center justify-center gap-2 rounded-2xl" style={{ color: "var(--tg-accent)" }} onClick={() => setConfirmOut(true)}>
        <LogOut size={16} /> {t("logout")}
      </button>
      {confirmOut && (
        <Confirm
          title="Log out?"
          body="This ends the Telegram session on this phone. Theme and customization stay."
          confirm="Logout"
          onCancel={() => setConfirmOut(false)}
          onOk={() => {
            setConfirmOut(false);
            props.onLogout();
          }}
        />
      )}
    </div>
  );
}

function Account() {
  const rows: [string, string][] = [
    ["Name", "Review Account"],
    ["Username", "@review"],
    ["Phone", "+88010••••••"],
    ["Profile", "Sample profile for layout review. The Android app shows only fields Telegram returns."],
  ];
  return (
    <section className="glass rounded-3xl p-4">
      <div className="mb-3 flex items-center gap-3">
        <span className="grid size-12 place-items-center rounded-full text-lg" style={{ background: "color-mix(in srgb, var(--tg-primary) 16%, transparent)", color: "var(--tg-primary)" }}>R</span>
        <span>
          <span className="block font-medium">Review Account</span>
          <span className="block text-sm" style={{ color: "var(--tg-secondary)" }}>@review</span>
        </span>
      </div>
      {rows.filter(([k]) => k !== "Name").map(([k, v]) => (
        <p key={k} className="mt-3">
          <span className="block text-xs" style={{ color: "var(--tg-secondary)" }}>{k}</span>
          {v}
        </p>
      ))}
    </section>
  );
}

function PageHead({ title, onBack }: { title: string; onBack: () => void }) {
  return (
    <div className="mb-4 flex items-center gap-3">
      <button type="button" aria-label="Back" className="grid size-10 shrink-0 place-items-center rounded-2xl" style={{ background: "color-mix(in srgb, var(--tg-primary) 16%, transparent)", color: "var(--tg-primary)" }} onClick={onBack}>
        <ChevronLeft size={18} />
      </button>
      <h2 className="font-[family-name:var(--font-display)] text-2xl">{title}</h2>
    </div>
  );
}
function Toggle({ label, on, onChange }: { label: string; on: boolean; onChange: (v: boolean) => void }) {
  const at = useRef(0);
  function flip(e: SyntheticEvent) {
    e.preventDefault();
    const now = Date.now();
    if (now - at.current < 350) return;
    at.current = now;
    onChange(!on);
  }
  return (
    <button type="button" aria-pressed={on} className="my-2 flex min-h-14 w-full items-center justify-between gap-3 text-left" onPointerUp={flip} onClick={flip}>
      <span>{label}</span>
      <span className="tg-switch" data-on={on} aria-hidden="true"><i /></span>
    </button>
  );
}

function Confirm({ title, body, confirm, onOk, onCancel }: { title: string; body: string; confirm: string; onOk: () => void; onCancel: () => void }) {
  return (
    <div className="absolute inset-0 z-40 grid place-items-center bg-black/45 px-6" onClick={onCancel}>
      <div className="glass w-full max-w-sm rounded-3xl p-5" onClick={(e) => e.stopPropagation()}>
        <h3 className="text-lg font-medium">{title}</h3>
        <p className="mt-2 text-sm" style={{ color: "var(--tg-secondary)" }}>{body}</p>
        <div className="mt-4 flex justify-end gap-3">
          <button onClick={onCancel}>Cancel</button>
          <button style={{ color: "var(--tg-primary)" }} onClick={onOk}>{confirm}</button>
        </div>
      </div>
    </div>
  );
}

const GH_USER = "syotyojitdevnath-droid";

type GhUpdate = { id: string; repo: string; title: string; body: string; date: string; url: string; tag: string };

function repoRank(name: string) {
  const n = name.toLowerCase();
  if (n.includes("talegram")) return 3;
  if (n.includes("stream")) return 2;
  return 1;
}

async function loadGithubUpdates(): Promise<GhUpdate[]> {
  const headers = { Accept: "application/vnd.github+json" };
  const reposRes = await fetch(`https://api.github.com/users/${GH_USER}/repos?per_page=30&sort=updated`, { headers });
  if (!reposRes.ok) throw new Error(String(reposRes.status));
  const repos = (await reposRes.json()) as { name: string; full_name: string }[];
  const ordered = [...repos].sort((a, b) => repoRank(b.name) - repoRank(a.name));
  const out: GhUpdate[] = [];
  for (const repo of ordered.slice(0, 8)) {
    const res = await fetch(`https://api.github.com/repos/${repo.full_name}/releases?per_page=10`, { headers });
    if (!res.ok) continue;
    const releases = (await res.json()) as {
      id: number;
      draft?: boolean;
      name: string | null;
      tag_name: string;
      body: string | null;
      published_at: string | null;
      html_url: string;
    }[];
    for (const release of releases) {
      if (release.draft) continue;
      out.push({
        id: String(release.id),
        repo: repo.name,
        title: (release.name || release.tag_name || "Update").trim(),
        body: (release.body || "").trim(),
        date: release.published_at || "",
        url: release.html_url,
        tag: release.tag_name,
      });
    }
  }
  out.sort((a, b) => Date.parse(b.date || "0") - Date.parse(a.date || "0"));
  return out.slice(0, 12);
}

function UpdatesFeed({ t }: { t: (key: string) => string }) {
  const [items, setItems] = useState<GhUpdate[] | null>(null);
  const [error, setError] = useState("");
  const [tick, setTick] = useState(0);
  useEffect(() => {
    let live = true;
    setError("");
    setItems(null);
    loadGithubUpdates()
      .then((list) => {
        if (live) setItems(list);
      })
      .catch(() => {
        if (live) {
          setItems([]);
          setError("fail");
        }
      });
    return () => {
      live = false;
    };
  }, [tick]);
  return (
    <section>
      <div className="glass rounded-3xl p-4">
        <p className="text-xs" style={{ color: "var(--tg-secondary)" }}>{t("currentVersion")}</p>
        <p className="mt-1 font-[family-name:var(--font-display)] text-2xl">Talegram Stream</p>
        <p style={{ color: "var(--tg-primary)" }}>1.0.0</p>
      </div>
      <button type="button" className="mt-3 inline-flex items-center gap-2 text-sm" style={{ color: "var(--tg-primary)" }} onClick={() => setTick((n) => n + 1)}>
        <RefreshCw size={14} /> {t("refresh")}
      </button>
      {items === null && <p className="mt-4 text-sm" style={{ color: "var(--tg-secondary)" }}>{t("checking")}</p>}
      {error && <p className="mt-4 text-sm" style={{ color: "var(--tg-accent)" }}>{t("updatesFail")}</p>}
      {items && items.length === 0 && !error && (
        <div className="glass mt-3 rounded-3xl p-4">
          <p className="text-sm">{t("noUpdates")}</p>
          <a className="mt-2 inline-block text-sm underline" style={{ color: "var(--tg-primary)" }} href={`https://github.com/${GH_USER}`} target="_blank" rel="noreferrer">github.com/{GH_USER}</a>
        </div>
      )}
      <div className="mt-3 flex flex-col gap-2">
        {items?.map((item) => (
          <article key={item.id} className="glass rounded-3xl p-4">
            <p className="text-xs" style={{ color: "var(--tg-secondary)" }}>{item.repo} · {item.tag}{item.date ? ` · ${item.date.slice(0, 10)}` : ""}</p>
            <p className="mt-1 font-medium">{item.title}</p>
            {item.body && <p className="mt-2 max-h-40 overflow-y-auto whitespace-pre-wrap text-sm" style={{ color: "var(--tg-secondary)" }}>{item.body}</p>}
            <a className="mt-2 inline-block text-sm underline" style={{ color: "var(--tg-primary)" }} href={item.url} target="_blank" rel="noreferrer">{t("viewGitHub")}</a>
          </article>
        ))}
      </div>
    </section>
  );
}

function toHex(color: string) {
  if (color.startsWith("#") && color.length === 7) return color.toLowerCase();
  return "#7ee0c6";
}

function ColorSheet({
  label,
  value,
  hint,
  own,
  use,
  onPick,
  onClose,
}: {
  label: string;
  value: string;
  hint: string;
  own: string;
  use: string;
  onPick: (hex: string) => void;
  onClose: () => void;
}) {
  const [text, setText] = useState(value);
  const [hue, setHue] = useState(174);
  const [sat, setSat] = useState(72);
  const [lit, setLit] = useState(46);
  const current = cleanHex(text);
  function fromBars(h: number, s: number, l: number) {
    const next = hslToHex(h, s, l);
    setText(next);
    onPick(next);
  }
  return (
    <div className="absolute inset-0 z-50 flex items-end bg-black/55" onClick={onClose}>
      <div className="glass max-h-[88%] w-full overflow-y-auto rounded-t-3xl p-4 pb-6" onClick={(e) => e.stopPropagation()}>
        <div className="mb-3 flex items-center justify-between">
          <p className="font-medium">{label}</p>
          <button type="button" aria-label="Close" className="grid size-9 place-items-center rounded-2xl" onClick={onClose}><X size={16} /></button>
        </div>
        <div className="grid grid-cols-8 gap-2">
          {SWATCHES.map((swatch) => {
            const on = current === swatch;
            return (
              <button
                key={swatch}
                type="button"
                aria-label={swatch}
                className="aspect-square rounded-xl"
                style={{ background: swatch, boxShadow: on ? "0 0 0 2px var(--tg-text)" : "inset 0 0 0 1px color-mix(in srgb, #000 18%, transparent)" }}
                onClick={() => { setText(swatch); onPick(swatch); }}
              />
            );
          })}
        </div>
        <p className="mt-4 text-sm">{own}</p>
        <p className="text-xs" style={{ color: "var(--tg-secondary)" }}>{hint}</p>
        <div
          className="mt-3 h-8 rounded-full"
          style={{ background: "linear-gradient(90deg,#f00,#ff0,#0f0,#0ff,#00f,#f0f,#f00)" }}
          onPointerDown={(e) => dragBar(e, (n) => { const h = Math.round(n * 360); setHue(h); fromBars(h, sat, lit); })}
        />
        <div
          className="mt-2 h-8 rounded-full"
          style={{ background: `linear-gradient(90deg,#808080, ${hslToHex(hue, 100, 50)})` }}
          onPointerDown={(e) => dragBar(e, (n) => { const s = Math.round(n * 100); setSat(s); fromBars(hue, s, lit); })}
        />
        <div
          className="mt-2 h-8 rounded-full"
          style={{ background: `linear-gradient(90deg,#000, ${hslToHex(hue, sat, 50)}, #fff)` }}
          onPointerDown={(e) => dragBar(e, (n) => { const l = Math.round(8 + n * 84); setLit(l); fromBars(hue, sat, l); })}
        />
        <div className="mt-3 flex items-center gap-2">
          <span className="size-12 shrink-0 rounded-2xl" style={{ background: current ?? value, boxShadow: "inset 0 0 0 1px color-mix(in srgb, var(--tg-text) 20%, transparent)" }} />
          <input
            aria-label={own}
            value={text}
            spellCheck={false}
            className="glass min-h-12 flex-1 rounded-2xl px-3"
            onChange={(e) => {
              setText(e.target.value);
              const next = cleanHex(e.target.value);
              if (next) onPick(next);
            }}
          />
        </div>
        <button type="button" className="tg-btn mt-3" disabled={!current} onClick={() => current && (onPick(current), onClose())}>{use}</button>
      </div>
    </div>
  );
}
