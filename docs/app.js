/* Khimya TV for the browser. Plain JS, no build step. Plays free public streams (iptv-org, Free-TV). */
'use strict';

const $ = s => document.querySelector(s);
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

/* ---------- storage ---------- */
const store = {
  get(k, d) { try { const v = localStorage.getItem('ktv.' + k); return v == null ? d : JSON.parse(v); } catch { return d; } },
  set(k, v) { try { localStorage.setItem('ktv.' + k, JSON.stringify(v)); } catch { /* full or private mode */ } },
};
const S = {
  lang: store.get('lang', (() => { const l = (navigator.language || 'en').slice(0, 2); return ['fr', 'ar'].includes(l) ? l : 'en'; })()),
  langs: store.get('langs', ['Arabic', 'French', 'English']),
  hideAdult: store.get('hideAdult', true),
  numbers: store.get('numbers', true),
  country: store.get('country', ((navigator.language || '').split('-')[1] || '').toUpperCase()),
  favs: store.get('favs', []),
  recent: store.get('recent', []),
  prev: null,
  freetv: store.get('freetv', true), custom: store.get('custom', []),
  hideGeo: store.get('hideGeo', false), hide247: store.get('hide247', false), hideBroken: store.get('hideBroken', true), broken: store.get('broken', []),
  quality: store.get('quality', 'best'), buffer: store.get('buffer', 'normal'), scale: store.get('scale', 'fit'),
  autoSkip: store.get('autoSkip', true), invert: store.get('invert', false), infoTime: store.get('infoTime', 5), sleep: 0,
  theme: store.get('theme', 'khimya'), uiSize: store.get('uiSize', 'normal'), cardSize: store.get('cardSize', 'medium'),
  flags: store.get('flags', true), clock: store.get('clock', true),
  rowContinue: store.get('rowContinue', true), rowFavs: store.get('rowFavs', true), rowCountry: store.get('rowCountry', true),
  start: store.get('start', 'home'), splash: store.get('splash', 'short'),
};
const save = k => store.set(k, S[k]);

/* ---------- translations ---------- */
const T = {
  en: {
    home: 'Home', search: 'Search', favorites: 'Favorites', recent: 'Recent', all: 'All channels', categories: 'Categories',
    countries: 'Countries', settings: 'Settings', channels: n => `${n} channels`, international: 'International',
    loading: 'Loading channels…', tagline: 'FREE  ·  LIVE  ·  WORLDWIDE', continue: 'Continue watching', favRow: '★ Favorites',
    popularIn: c => `Popular in ${c}`, seeAll: 'See all', source: 'Source', hintCard: 'Enter to watch · S for favorite',
    searchHint: 'Search channels, categories or countries…', searchTitle: 'Find a channel', searchBody: 'Try “news”, “Belgium” or “jazz”.',
    noResults: 'No results', noResultsBody: q => `Nothing matches “${q}”.`,
    favEmpty: 'No favorites yet', favEmptyBody: 'Press S on a channel, right-click it, or use ★ in the player.',
    recentEmpty: 'Nothing watched yet', recentEmptyBody: 'Channels you watch will show up here.', nothing: 'Nothing here',
    tuning: n => `Tuning to ${n}…`, unavailable: n => `${n} is unavailable`,
    unavailableWhy: 'The stream is offline, region-locked, or blocks web browsers. It may still work in the Android TV app.',
    skipping: 'Skipping to the next channel…', live: 'LIVE', connecting: 'CONNECTING', offline: 'OFFLINE',
    playerHints: '▲▼ zap · ◀ list · 0-9 number · 0 = previous · S ★ · F fullscreen', tapSound: 'Click or press any key for sound',
    noChannel: n => `No channel ${n}`, noPrevious: 'No previous channel yet',
    favAdded: n => `★ Added ${n} to favorites`, favRemoved: n => `Removed ${n} from favorites`,
    appLang: 'App language', chLangs: 'Channel languages', allLangs: 'All languages', allLangsSub: 'Every channel, any language (slower)',
    content: 'Content', hideAdult: 'Hide adult channels', country: 'Preferred country', noPref: 'No preference',
    appearance: 'Appearance', numbers: 'Show channel numbers', data: 'Your data', clearHistory: 'Clear watch history',
    clearFavs: 'Clear favorites', cleared: 'Done', about: 'About', loaded: n => `Loaded ${n} channels`,
    httpNote: n => `${n} channels only offer insecure http:// streams, which browsers block on this page. The Android TV app plays them.`,
    aboutText: 'Khimya TV plays only free, publicly available streams (iptv-org and Free-TV). It doesn\'t host any content. Get the Android TV app on GitHub.',
    loadFail: 'Could not load the channel lists. Check your connection.',
  },
  fr: {
    home: 'Accueil', search: 'Recherche', favorites: 'Favoris', recent: 'Récents', all: 'Toutes les chaînes', categories: 'Catégories',
    countries: 'Pays', settings: 'Paramètres', channels: n => `${n} chaînes`, international: 'International',
    loading: 'Chargement des chaînes…', tagline: 'GRATUIT  ·  EN DIRECT  ·  MONDE ENTIER', continue: 'Reprendre', favRow: '★ Favoris',
    popularIn: c => `Populaire : ${c}`, seeAll: 'Tout voir', source: 'Source', hintCard: 'Entrée pour regarder · S pour favori',
    searchHint: 'Chercher une chaîne, catégorie ou pays…', searchTitle: 'Trouver une chaîne', searchBody: 'Essayez « info », « Belgique » ou « jazz ».',
    noResults: 'Aucun résultat', noResultsBody: q => `Rien ne correspond à « ${q} ».`,
    favEmpty: 'Pas encore de favoris', favEmptyBody: 'Appuyez sur S sur une chaîne, faites un clic droit, ou utilisez ★ dans le lecteur.',
    recentEmpty: 'Rien regardé pour l\'instant', recentEmptyBody: 'Les chaînes regardées apparaîtront ici.', nothing: 'Rien ici',
    tuning: n => `Connexion à ${n}…`, unavailable: n => `${n} est indisponible`,
    unavailableWhy: 'Le flux est hors ligne, bloqué dans votre région ou refuse les navigateurs. Il marche peut-être dans l\'appli Android TV.',
    skipping: 'Passage à la chaîne suivante…', live: 'DIRECT', connecting: 'CONNEXION', offline: 'HORS LIGNE',
    playerHints: '▲▼ zapper · ◀ liste · 0-9 numéro · 0 = précédente · S ★ · F plein écran', tapSound: 'Cliquez ou appuyez sur une touche pour le son',
    noChannel: n => `Pas de chaîne ${n}`, noPrevious: 'Pas encore de chaîne précédente',
    favAdded: n => `★ ${n} ajoutée aux favoris`, favRemoved: n => `${n} retirée des favoris`,
    appLang: 'Langue de l\'application', chLangs: 'Langues des chaînes', allLangs: 'Toutes les langues', allLangsSub: 'Toutes les chaînes, toutes langues (plus lent)',
    content: 'Contenu', hideAdult: 'Masquer les chaînes adultes', country: 'Pays préféré', noPref: 'Aucune préférence',
    appearance: 'Apparence', numbers: 'Afficher les numéros', data: 'Vos données', clearHistory: 'Effacer l\'historique',
    clearFavs: 'Effacer les favoris', cleared: 'C\'est fait', about: 'À propos', loaded: n => `${n} chaînes chargées`,
    httpNote: n => `${n} chaînes n'ont que des flux http:// non sécurisés, bloqués par les navigateurs sur cette page. L'appli Android TV les lit.`,
    aboutText: 'Khimya TV ne lit que des flux gratuits et publics (iptv-org et Free-TV). Aucun contenu n\'est hébergé. L\'appli Android TV est sur GitHub.',
    loadFail: 'Impossible de charger les listes de chaînes. Vérifiez la connexion.',
  },
  ar: {
    home: 'الرئيسية', search: 'بحث', favorites: 'المفضلة', recent: 'شوهد مؤخراً', all: 'كل القنوات', categories: 'الفئات',
    countries: 'الدول', settings: 'الإعدادات', channels: n => `${n} قناة`, international: 'دولي',
    loading: 'جارٍ تحميل القنوات…', tagline: 'مجاني  ·  مباشر  ·  من كل العالم', continue: 'تابع المشاهدة', favRow: '★ المفضلة',
    popularIn: c => `الأكثر شعبية في ${c}`, seeAll: 'عرض الكل', source: 'المصدر', hintCard: 'Enter للمشاهدة · S للمفضلة',
    searchHint: 'ابحث عن قناة أو فئة أو دولة…', searchTitle: 'ابحث عن قناة', searchBody: 'جرّب «أخبار» أو «بلجيكا» أو «jazz».',
    noResults: 'لا توجد نتائج', noResultsBody: q => `لا شيء يطابق «${q}».`,
    favEmpty: 'لا توجد مفضلة بعد', favEmptyBody: 'اضغط S على قناة، أو انقر بالزر الأيمن، أو استخدم ★ في المشغل.',
    recentEmpty: 'لم تشاهد شيئاً بعد', recentEmptyBody: 'القنوات التي تشاهدها ستظهر هنا.', nothing: 'لا شيء هنا',
    tuning: n => `جارٍ الاتصال بـ ${n}…`, unavailable: n => `${n} غير متاحة`,
    unavailableWhy: 'البث متوقف أو محجوب في منطقتك أو يمنع المتصفحات. قد يعمل في تطبيق Android TV.',
    skipping: 'الانتقال إلى القناة التالية…', live: 'مباشر', connecting: 'جارٍ الاتصال', offline: 'غير متصل',
    playerHints: '▲▼ تبديل · ◀ القائمة · 0-9 رقم · 0 = السابقة · S ★ · F ملء الشاشة', tapSound: 'انقر أو اضغط أي زر لتشغيل الصوت',
    noChannel: n => `لا توجد قناة ${n}`, noPrevious: 'لا توجد قناة سابقة بعد',
    favAdded: n => `★ أُضيفت ${n} إلى المفضلة`, favRemoved: n => `أُزيلت ${n} من المفضلة`,
    appLang: 'لغة التطبيق', chLangs: 'لغات القنوات', allLangs: 'كل اللغات', allLangsSub: 'كل القنوات بكل اللغات (أبطأ)',
    content: 'المحتوى', hideAdult: 'إخفاء قنوات البالغين', country: 'الدولة المفضلة', noPref: 'بدون تفضيل',
    appearance: 'المظهر', numbers: 'إظهار أرقام القنوات', data: 'بياناتك', clearHistory: 'مسح سجل المشاهدة',
    clearFavs: 'مسح المفضلة', cleared: 'تم', about: 'حول التطبيق', loaded: n => `تم تحميل ${n} قناة`,
    httpNote: n => `${n} قناة لا تقدم إلا بثاً غير آمن http:// تمنعه المتصفحات في هذه الصفحة. تطبيق Android TV يشغلها.`,
    aboutText: 'Khimya TV يشغّل فقط بثاً مجانياً ومتاحاً للعموم (iptv-org و Free-TV) ولا يستضيف أي محتوى. تطبيق Android TV متوفر على GitHub.',
    loadFail: 'تعذّر تحميل قوائم القنوات. تحقق من الاتصال.',
  },
  darija: {
    home: 'الدار', search: 'قلّب', favorites: 'اللي عجبوني', recent: 'اللي تفرجت فيهم', all: 'كاع القنوات', categories: 'الأنواع',
    countries: 'البلدان', settings: 'الريگلاج', channels: n => `${n} قناة`, international: 'دولي',
    loading: 'كنجيبو ليك القنوات…', tagline: 'فابور  ·  مباشر  ·  من كاع الدنيا', continue: 'كمّل التفرج', favRow: '★ اللي عجبوني',
    popularIn: c => `المشهورين ف ${c}`, seeAll: 'شوف كلشي', source: 'المصدر', hintCard: 'Enter باش تتفرج · S للمفضلة',
    searchHint: 'قلّب على قناة، نوع ولا بلاد…', searchTitle: 'لقا شي قناة', searchBody: 'جرّب «أخبار»، «بلجيكا» ولا «jazz».',
    noResults: 'ما لقينا والو', noResultsBody: q => `حتى حاجة ما كتشبه «${q}».`,
    favEmpty: 'مازال ما عندك مفضلة', favEmptyBody: 'ورّك S على شي قناة، كليكي عليها بالليمن، ولا ورّك ★ وانت كتفرج.',
    recentEmpty: 'مازال ما تفرجتي ف والو', recentEmptyBody: 'القنوات اللي غادي تتفرج فيهم غادي يبانو هنا.', nothing: 'والو هنا',
    tuning: n => `كنحلّو ${n}…`, unavailable: n => `${n} ما خداماش دابا`,
    unavailableWhy: 'القناة طافية، ولا ممنوعة ف بلادك، ولا ما كتخدمش ف البراوزر. يمكن تخدم ف التطبيق ديال Android TV.',
    skipping: 'دايزين للقناة اللي من بعد…', live: 'مباشر', connecting: 'كنتّاصلو', offline: 'طافية',
    playerHints: '▲▼ بدّل · ◀ اللائحة · 0-9 رقم · 0 = اللي قبل · S ★ · F الشاشة كاملة', tapSound: 'كليكي ولا ورّك على شي بوطونة باش يخرج الصوت',
    noChannel: n => `ماكايناش القناة ${n}`, noPrevious: 'ماكايناش قناة قبل',
    favAdded: n => `★ تزادت ${n} للمفضلة`, favRemoved: n => `تحيدات ${n} من المفضلة`,
    appLang: 'لغة التطبيق', chLangs: 'لغات القنوات', allLangs: 'كاع اللغات', allLangsSub: 'كاع القنوات بكاع اللغات (بشوية)',
    content: 'المحتوى', hideAdult: 'خبّي قنوات الكبار', country: 'البلاد المفضلة', noPref: 'بلا تفضيل',
    appearance: 'الشكل', numbers: 'بيّن الأرقام ديال القنوات', data: 'المعلومات ديالك', clearHistory: 'مسح التاريخ ديال التفرج',
    clearFavs: 'مسح المفضلة', cleared: 'تّصاوبات', about: 'على التطبيق', loaded: n => `تجابو ${n} قناة`,
    httpNote: n => `${n} قناة عندها غير http:// اللي ماشي مأمّن، والبراوزر كيمنعو ف هاد الصفحة. التطبيق ديال Android TV كيشغلهم.`,
    aboutText: 'Khimya TV كيشغّل غير القنوات الفابور والعمومية (iptv-org و Free-TV) وما كيخبّي حتى محتوى عندو. التطبيق ديال Android TV كاين ف GitHub.',
    loadFail: 'ما قدرناش نجيبو القنوات. شوف الكونيكسيون.',
  },
};
/* Settings shared with the Android TV app (same wording). */
const X = {
  en: {
    secPlaylists: 'Playlists & sources', secPlayback: 'Playback', secHome: 'Home screen', secStartup: 'Startup',
    iptvSub: 'Community list of publicly available channels', freetvSub: 'Curated free-to-air channels, organised by country',
    addPlaylist: '＋  Add your own M3U playlist', addPlaylistSub: 'Paste an M3U / M3U8 link. Its server must allow web browsers.',
    nameField: 'Name', urlField: 'Playlist URL', add: 'Add playlist', addWarn: 'Only add playlists you have the right to watch.',
    playlistAdded: 'Playlist added', playlistExists: 'That playlist is already added', playlistFail: 'Could not load that playlist in the browser',
    confirmRemove: n => `Remove playlist “${n}”?`, removeHint: 'Press Enter to remove', srcFailed: 'Could not load',
    refreshNow: '⟳  Refresh all playlists now', refreshNowSub: 'Download the latest channel lists',
    hideGeo: 'Hide geo-restricted channels', hideGeoSub: 'Channels that may only work in their home country',
    hide247: 'Hide part-time channels', hide247Sub: 'Channels that don\'t broadcast 24/7',
    hideBroken: 'Hide offline channels', hideBrokenSub: 'Hide channels that failed to play or failed a scan',
    scan: '🩺  Scan for offline channels', scanSub: 'Tests every stream in this browser and hides the ones that don\'t play',
    scanStop: (d, n, b) => `■  Stop scan — ${d} / ${n} tested, ${b} offline`, scanDone: n => `Scan finished: ${n} offline channels hidden`, scanCancelled: 'Scan cancelled',
    restore: '↺  Restore offline channels', restoreSub: n => `${n} channels currently marked offline`, restored: 'All channels restored',
    quality: 'Video quality', qualityL: { auto: 'Auto (adapts to connection)', best: 'Best (up to 4K, steps down if slow)', saver: 'Data saver (720p max)' },
    qualityMenu: 'Quality', qualityAuto: 'Auto',
    buffer: 'Buffer', bufferL: { low: 'Low latency', normal: 'Balanced', large: 'Smooth (large)' },
    scaling: 'Video scaling', scaleL: { fit: 'Fit', fill: 'Stretch', zoom: 'Zoom / crop' },
    autoSkip: 'Skip offline channels automatically', autoSkipSub: 'When zapping onto a dead stream, jump to the next one',
    invert: 'Invert ▲ / ▼ zapping', invertSub: 'Make ▲ go to the next channel',
    infoTime: 'Channel info display time', seconds: n => `${n} seconds`,
    sleep: 'Sleep timer', sleepL: n => (n ? `${n} min` : 'Off'), sleepSet: n => `Sleep timer: player stops in ${n} min`, sleepOff: 'Sleep timer off', sleepEnded: 'Sleep timer ended – good night 🌙',
    theme: 'Theme', themeL: { khimya: 'Khimya (black & red)', blood: 'Blood moon', midnight: 'Midnight blue', emerald: 'Emerald', royal: 'Royal purple', sunset: 'Sunset orange', rose: 'Rose' },
    uiSize: 'Interface size', sizeL: { compact: 'Compact', normal: 'Normal', large: 'Large' },
    cardSize: 'Card size', cardL: { small: 'Small', medium: 'Medium', large: 'Large' },
    flags: 'Show country flags', flagsSub: 'Display a flag next to each channel name',
    clock: 'Show clock', clockSub: 'Small clock in the corner',
    rowContinue: '“Continue watching” row', rowFavs: '“Favorites” row', rowCountry: '“Popular in my country” row',
    start: 'Open on', startL: { home: 'Home', favs: 'Favorites', all: 'All channels', last: 'Last watched channel' },
    splash: 'Loading animation', splashL: { full: 'Full', short: 'Short', off: 'Off' },
    playerHints: '▲▼ zap · ◀ list · ▶ quality · 0-9 number · 0 = previous · S ★ · F fullscreen',
  },
  fr: {
    secPlaylists: 'Listes & sources', secPlayback: 'Lecture', secHome: 'Écran d\'accueil', secStartup: 'Démarrage',
    iptvSub: 'Liste communautaire de chaînes publiques', freetvSub: 'Chaînes gratuites sélectionnées, classées par pays',
    addPlaylist: '＋  Ajouter votre liste M3U', addPlaylistSub: 'Collez un lien M3U / M3U8. Son serveur doit accepter les navigateurs.',
    nameField: 'Nom', urlField: 'URL de la liste', add: 'Ajouter', addWarn: 'N\'ajoutez que des listes que vous avez le droit de regarder.',
    playlistAdded: 'Liste ajoutée', playlistExists: 'Cette liste est déjà ajoutée', playlistFail: 'Impossible de charger cette liste dans le navigateur',
    confirmRemove: n => `Retirer la liste « ${n} » ?`, removeHint: 'Entrée pour la retirer', srcFailed: 'Échec du chargement',
    refreshNow: '⟳  Mettre à jour toutes les listes', refreshNowSub: 'Télécharger les dernières listes de chaînes',
    hideGeo: 'Masquer les chaînes restreintes', hideGeoSub: 'Chaînes qui ne marchent que dans leur pays',
    hide247: 'Masquer les chaînes à temps partiel', hide247Sub: 'Chaînes qui ne diffusent pas 24h/24',
    hideBroken: 'Masquer les chaînes hors ligne', hideBrokenSub: 'Masque les chaînes qui n\'ont pas pu être lues',
    scan: '🩺  Rechercher les chaînes hors ligne', scanSub: 'Teste chaque flux dans ce navigateur et masque ceux qui ne marchent pas',
    scanStop: (d, n, b) => `■  Arrêter — ${d} / ${n} testées, ${b} hors ligne`, scanDone: n => `Analyse terminée : ${n} chaînes hors ligne masquées`, scanCancelled: 'Analyse annulée',
    restore: '↺  Restaurer les chaînes hors ligne', restoreSub: n => `${n} chaînes marquées hors ligne`, restored: 'Toutes les chaînes restaurées',
    quality: 'Qualité vidéo', qualityL: { auto: 'Auto (selon la connexion)', best: 'Meilleure (jusqu\'à 4K, baisse si lent)', saver: 'Économie (720p max)' },
    qualityMenu: 'Qualité', qualityAuto: 'Auto',
    buffer: 'Mémoire tampon', bufferL: { low: 'Faible latence', normal: 'Équilibré', large: 'Fluide (grand)' },
    scaling: 'Format vidéo', scaleL: { fit: 'Adapter', fill: 'Étirer', zoom: 'Zoom / rogner' },
    autoSkip: 'Passer les chaînes hors ligne', autoSkipSub: 'Sur un flux mort, passer automatiquement à la suivante',
    invert: 'Inverser ▲ / ▼', invertSub: '▲ passe à la chaîne suivante',
    infoTime: 'Durée d\'affichage des infos', seconds: n => `${n} secondes`,
    sleep: 'Minuterie de veille', sleepL: n => (n ? `${n} min` : 'Désactivée'), sleepSet: n => `Minuterie : arrêt dans ${n} min`, sleepOff: 'Minuterie désactivée', sleepEnded: 'Minuterie terminée – bonne nuit 🌙',
    theme: 'Thème', themeL: { khimya: 'Khimya (noir & rouge)', blood: 'Lune de sang', midnight: 'Bleu nuit', emerald: 'Émeraude', royal: 'Violet royal', sunset: 'Coucher de soleil', rose: 'Rose' },
    uiSize: 'Taille de l\'interface', sizeL: { compact: 'Compacte', normal: 'Normale', large: 'Grande' },
    cardSize: 'Taille des vignettes', cardL: { small: 'Petite', medium: 'Moyenne', large: 'Grande' },
    flags: 'Afficher les drapeaux', flagsSub: 'Un drapeau à côté du nom de chaque chaîne',
    clock: 'Afficher l\'horloge', clockSub: 'Petite horloge dans le coin',
    rowContinue: 'Rangée « Reprendre »', rowFavs: 'Rangée « Favoris »', rowCountry: 'Rangée « Populaire dans mon pays »',
    start: 'Ouvrir sur', startL: { home: 'Accueil', favs: 'Favoris', all: 'Toutes les chaînes', last: 'Dernière chaîne regardée' },
    splash: 'Animation de chargement', splashL: { full: 'Complète', short: 'Courte', off: 'Désactivée' },
    playerHints: '▲▼ zapper · ◀ liste · ▶ qualité · 0-9 numéro · 0 = précédente · S ★ · F plein écran',
  },
  ar: {
    secPlaylists: 'القوائم والمصادر', secPlayback: 'التشغيل', secHome: 'الشاشة الرئيسية', secStartup: 'عند الفتح',
    iptvSub: 'قائمة مجتمعية لقنوات متاحة للعموم', freetvSub: 'قنوات مجانية مختارة مرتبة حسب الدولة',
    addPlaylist: '＋  أضف قائمة M3U خاصة بك', addPlaylistSub: 'الصق رابط M3U / M3U8. يجب أن يسمح خادمه بالمتصفحات.',
    nameField: 'الاسم', urlField: 'رابط القائمة', add: 'إضافة', addWarn: 'أضف فقط القوائم التي يحق لك مشاهدتها.',
    playlistAdded: 'تمت إضافة القائمة', playlistExists: 'هذه القائمة مضافة مسبقاً', playlistFail: 'تعذّر تحميل هذه القائمة في المتصفح',
    confirmRemove: n => `حذف القائمة «${n}»؟`, removeHint: 'اضغط Enter لحذفها', srcFailed: 'تعذّر التحميل',
    refreshNow: '⟳  حدّث كل القوائم الآن', refreshNowSub: 'تنزيل أحدث قوائم القنوات',
    hideGeo: 'إخفاء القنوات المقيدة جغرافياً', hideGeoSub: 'قنوات قد لا تعمل إلا في بلدها',
    hide247: 'إخفاء القنوات غير الدائمة', hide247Sub: 'قنوات لا تبث على مدار الساعة',
    hideBroken: 'إخفاء القنوات التي لا تعمل', hideBrokenSub: 'يخفي القنوات التي فشل تشغيلها',
    scan: '🩺  فحص القنوات التي لا تعمل', scanSub: 'يختبر كل بث في هذا المتصفح ويخفي ما لا يعمل',
    scanStop: (d, n, b) => `■  إيقاف الفحص — ${d} / ${n}، ${b} لا تعمل`, scanDone: n => `انتهى الفحص: تم إخفاء ${n} قناة لا تعمل`, scanCancelled: 'تم إلغاء الفحص',
    restore: '↺  استعادة القنوات المخفية', restoreSub: n => `${n} قناة مخفية حالياً`, restored: 'تمت استعادة كل القنوات',
    quality: 'جودة الفيديو', qualityL: { auto: 'تلقائي (حسب الاتصال)', best: 'أفضل جودة (حتى 4K، تنخفض إذا ضعف الاتصال)', saver: 'توفير البيانات (720p كحد أقصى)' },
    qualityMenu: 'الجودة', qualityAuto: 'تلقائي',
    buffer: 'التخزين المؤقت', bufferL: { low: 'تأخير منخفض', normal: 'متوازن', large: 'سلس (كبير)' },
    scaling: 'حجم الصورة', scaleL: { fit: 'ملاءمة', fill: 'تمديد', zoom: 'تكبير / قص' },
    autoSkip: 'تخطي القنوات المعطلة تلقائياً', autoSkipSub: 'عند الوصول لبث معطّل، الانتقال للقناة التالية',
    invert: 'عكس ▲ / ▼', invertSub: '▲ تنتقل إلى القناة التالية',
    infoTime: 'مدة عرض معلومات القناة', seconds: n => `${n} ثوانٍ`,
    sleep: 'مؤقت النوم', sleepL: n => (n ? `${n} دقيقة` : 'متوقف'), sleepSet: n => `مؤقت النوم: سيتوقف التشغيل بعد ${n} دقيقة`, sleepOff: 'تم إيقاف مؤقت النوم', sleepEnded: 'انتهى مؤقت النوم – تصبح على خير 🌙',
    theme: 'السمة', themeL: { khimya: 'خيمية (أسود وأحمر)', blood: 'القمر الدموي', midnight: 'أزرق ليلي', emerald: 'زمردي', royal: 'بنفسجي ملكي', sunset: 'غروب برتقالي', rose: 'وردي' },
    uiSize: 'حجم الواجهة', sizeL: { compact: 'صغير', normal: 'عادي', large: 'كبير' },
    cardSize: 'حجم البطاقات', cardL: { small: 'صغير', medium: 'متوسط', large: 'كبير' },
    flags: 'إظهار الأعلام', flagsSub: 'علم بجانب اسم كل قناة',
    clock: 'إظهار الساعة', clockSub: 'ساعة صغيرة في الزاوية',
    rowContinue: 'صف «تابع المشاهدة»', rowFavs: 'صف «المفضلة»', rowCountry: 'صف «الأكثر شعبية في بلدي»',
    start: 'الفتح على', startL: { home: 'الرئيسية', favs: 'المفضلة', all: 'كل القنوات', last: 'آخر قناة شوهدت' },
    splash: 'حركة التحميل', splashL: { full: 'كاملة', short: 'قصيرة', off: 'متوقفة' },
    playerHints: '▲▼ تبديل · ▶ القائمة · ◀ الجودة · 0-9 رقم · 0 = السابقة · S ★ · F ملء الشاشة',
  },
  darija: {
    secPlaylists: 'الليستات والمصادر', secPlayback: 'التشغيل', secHome: 'الصفحة الرئيسية', secStartup: 'ملي كيتحل',
    iptvSub: 'ليستة ديال القنوات العمومية', freetvSub: 'قنوات فابور مختارة، مرتبة على حساب البلاد',
    addPlaylist: '＋  زيد الليستة M3U ديالك', addPlaylistSub: 'لصق شي رابط M3U / M3U8. خاص السيرفر ديالو يقبل البراوزر.',
    nameField: 'السمية', urlField: 'رابط الليستة', add: 'زيد', addWarn: 'زيد غير الليستات اللي عندك الحق تتفرج فيهم.',
    playlistAdded: 'الليستة تزادت', playlistExists: 'هاد الليستة راه كاينة', playlistFail: 'ما قدرناش نجيبو هاد الليستة ف البراوزر',
    confirmRemove: n => `نحيدو الليستة «${n}»؟`, removeHint: 'ورّك Enter باش تحيدها', srcFailed: 'ما تجاباتش',
    refreshNow: '⟳  جدّد كاع الليستات دابا', refreshNowSub: 'جيب آخر ليستات ديال القنوات',
    hideGeo: 'خبّي القنوات اللي خدامة غير ف بلادها', hideGeoSub: 'قنوات يمكن ما يخدموش برا بلادهم',
    hide247: 'خبّي القنوات اللي ماشي ديما خدامة', hide247Sub: 'قنوات ما كيبثوش 24 ساعة',
    hideBroken: 'خبّي القنوات الطافية', hideBrokenSub: 'كيخبّي القنوات اللي ما بغاوش يخدمو',
    scan: '🩺  فتّش على القنوات الطافية', scanSub: 'كيجرّب كل بث ف هاد البراوزر وكيخبّي اللي ما خدامش',
    scanStop: (d, n, b) => `■  حبس الفحص — ${d} / ${n}، ${b} طافية`, scanDone: n => `سالا الفحص: تخباو ${n} قناة طافية`, scanCancelled: 'الفحص تحبس',
    restore: '↺  رجّع القنوات المخبية', restoreSub: n => `${n} قناة مخبية دابا`, restored: 'كاع القنوات رجعو',
    quality: 'الكواليتي ديال الفيديو', qualityL: { auto: 'أوتوماتيك (على حساب الكونيكسيون)', best: 'أحسن كواليتي (حتى 4K، كتنقص إلا ضعاف الكونيكسيون)', saver: 'قتصد الانترنيت (720p ماكس)' },
    qualityMenu: 'الكواليتي', qualityAuto: 'أوتوماتيك',
    buffer: 'البافر', bufferL: { low: 'زربان', normal: 'متوازن', large: 'مرتاح (كبير)' },
    scaling: 'قد التصويرة', scaleL: { fit: 'على قدها', fill: 'مجبودة', zoom: 'زوم' },
    autoSkip: 'دوز القنوات الطافية بوحدك', autoSkipSub: 'إلا طحتي على بث طافي، دوز للي من بعدو',
    invert: 'قلب ▲ / ▼', invertSub: '▲ كتدّيك للقناة اللي من بعد',
    infoTime: 'شحال تبان المعلومات', seconds: n => `${n} ثواني`,
    sleep: 'مؤقت النعاس', sleepL: n => (n ? `${n} دقيقة` : 'طافي'), sleepSet: n => `مؤقت النعاس: غادي يطفا من بعد ${n} دقيقة`, sleepOff: 'مؤقت النعاس طافي', sleepEnded: 'سالا المؤقت – تصبح على خير 🌙',
    theme: 'الثيم', themeL: { khimya: 'خيمية (كحل وحمر)', blood: 'القمر الدموي', midnight: 'زرق ديال الليل', emerald: 'خضر زمردي', royal: 'موف ملكي', sunset: 'ليموني ديال الغروب', rose: 'وردي' },
    uiSize: 'قد الواجهة', sizeL: { compact: 'صغيرة', normal: 'عادية', large: 'كبيرة' },
    cardSize: 'قد الكارطات', cardL: { small: 'صغيرة', medium: 'متوسطة', large: 'كبيرة' },
    flags: 'بيّن الرايات', flagsSub: 'راية حدا سمية كل قناة',
    clock: 'بيّن الساعة', clockSub: 'ساعة صغيرة ف الركنة',
    rowContinue: 'سطر «كمّل التفرج»', rowFavs: 'سطر «اللي عجبوني»', rowCountry: 'سطر «المشهورين ف بلادي»',
    start: 'يتحل على', startL: { home: 'الدار', favs: 'اللي عجبوني', all: 'كاع القنوات', last: 'آخر قناة تفرجت فيها' },
    splash: 'أنيماسيون التحميل', splashL: { full: 'كاملة', short: 'قصيرة', off: 'طافية' },
    playerHints: '▲▼ بدّل · ▶ اللائحة · ◀ الكواليتي · 0-9 رقم · 0 = اللي قبل · S ★ · F الشاشة كاملة',
  },
};
for (const k in X) Object.assign(T[k], X[k]);
const CHOICES = {
  quality: ['auto', 'best', 'saver'], buffer: ['low', 'normal', 'large'], scale: ['fit', 'fill', 'zoom'], infoTime: [3, 5, 10],
  sleep: [0, 15, 30, 60, 90, 120], theme: ['khimya', 'blood', 'midnight', 'emerald', 'royal', 'sunset', 'rose'],
  uiSize: ['compact', 'normal', 'large'], cardSize: ['small', 'medium', 'large'], start: ['home', 'favs', 'all', 'last'], splash: ['full', 'short', 'off'],
};
const THEMES = {
  khimya: ['#050506', '#141416', '#26262a', '#e8132f'], blood: ['#0a0203', '#1a0a0c', '#331418', '#b3001b'],
  midnight: ['#05070d', '#111726', '#1e2740', '#3d8bff'], emerald: ['#030806', '#0f1a15', '#1b2e25', '#10b981'],
  royal: ['#07050d', '#16122a', '#261f45', '#8b5cf6'], sunset: ['#0a0603', '#1c130b', '#33230f', '#f97316'],
  rose: ['#0b0507', '#1e1014', '#351a22', '#ec4899'],
};
const LANG_NAMES = { en: 'English', fr: 'Français', ar: 'العربية', darija: 'الدارجة المغربية' };
const CATS = {
  fr: { News: 'Infos', Sports: 'Sport', Movies: 'Films', Series: 'Séries', Kids: 'Enfants', Music: 'Musique', Documentary: 'Documentaires', Entertainment: 'Divertissement', Comedy: 'Comédie', Lifestyle: 'Art de vivre', 'Food & Cooking': 'Cuisine', 'Travel & Outdoor': 'Voyage & Nature', 'Science & Tech': 'Sciences & Tech', Religious: 'Religion', Business: 'Économie', 'Education & Culture': 'Éducation & Culture', Local: 'Local', Weather: 'Météo', Shopping: 'Shopping', 'Classic TV': 'TV classique', 'Public & Government': 'Chaînes publiques', Gaming: 'Jeux vidéo', 'Anime & Animation': 'Animés & Animation', 'Crime & Mystery': 'Crime & Enquêtes', General: 'Généraliste', Adult: 'Adulte' },
  ar: { News: 'أخبار', Sports: 'رياضة', Movies: 'أفلام', Series: 'مسلسلات', Kids: 'أطفال', Music: 'موسيقى', Documentary: 'وثائقي', Entertainment: 'ترفيه', Comedy: 'كوميديا', Lifestyle: 'نمط الحياة', 'Food & Cooking': 'طبخ', 'Travel & Outdoor': 'سفر وطبيعة', 'Science & Tech': 'علوم وتكنولوجيا', Religious: 'دينية', Business: 'اقتصاد', 'Education & Culture': 'تعليم وثقافة', Local: 'محلية', Weather: 'طقس', Shopping: 'تسوق', 'Classic TV': 'تلفزيون كلاسيكي', 'Public & Government': 'قنوات عمومية', Gaming: 'ألعاب فيديو', 'Anime & Animation': 'أنمي ورسوم متحركة', 'Crime & Mystery': 'جريمة وغموض', General: 'عامة', Adult: 'للبالغين' },
  darija: { News: 'الأخبار', Sports: 'الرياضة', Movies: 'الأفلام', Series: 'المسلسلات', Kids: 'الدراري', Music: 'الموسيقى', Documentary: 'الوثائقيات', Entertainment: 'النشاط', Comedy: 'الضحك', Lifestyle: 'ستيل ديال الحياة', 'Food & Cooking': 'الماكلة', 'Travel & Outdoor': 'السفر والطبيعة', 'Science & Tech': 'العلوم والتكنولوجيا', Religious: 'الدين', Business: 'البيزنس', 'Education & Culture': 'القراية والثقافة', Local: 'المحلي', Weather: 'الطقس', Shopping: 'التقدية', 'Classic TV': 'التلفزة ديال زمان', 'Public & Government': 'القنوات العمومية', Gaming: 'الجيمينغ', 'Anime & Animation': 'الرسوم المتحركة', 'Crime & Mystery': 'الجريمة والغموض', General: 'عامة', Adult: 'للكبار' },
};
let t = T[S.lang] || T.en;
const uiLocale = () => (S.lang === 'darija' ? 'ar-MA' : S.lang);
const catName = c => (CATS[S.lang] || {})[c] || c;

/* ---------- countries & languages ---------- */
const LANGS = [['Arabic', 'ar', 'ara'], ['French', 'fr', 'fra'], ['English', 'en', 'eng'], ['Russian', 'ru', 'rus'], ['Spanish', 'es', 'spa'],
  ['Portuguese', 'pt', 'por'], ['German', 'de', 'deu'], ['Italian', 'it', 'ita'], ['Turkish', 'tr', 'tur'], ['Persian', 'fa', 'fas'],
  ['Hindi', 'hi', 'hin'], ['Chinese', 'zh', 'zho'], ['Dutch', 'nl', 'nld'], ['Ukrainian', 'uk', 'ukr']];
const regionEn = new Intl.DisplayNames(['en'], { type: 'region', fallback: 'none' });
const ISO = new Set();
const COUNTRY_BY_NAME = {};
for (let a = 65; a <= 90; a++) for (let b = 65; b <= 90; b++) {
  const c = String.fromCharCode(a, b);
  let n; try { n = regionEn.of(c); } catch { n = null; }
  if (n && n !== c && n !== 'Unknown Region' && !/^[A-Z]{2}$/.test(n)) { ISO.add(c); COUNTRY_BY_NAME[n.toLowerCase()] = c; }
}
Object.assign(COUNTRY_BY_NAME, { uk: 'GB', usa: 'US', england: 'GB', russia: 'RU', 'south korea': 'KR', korea: 'KR', 'czech republic': 'CZ',
  iran: 'IR', syria: 'SY', vietnam: 'VN', taiwan: 'TW', bosnia: 'BA', macedonia: 'MK', moldova: 'MD', venezuela: 'VE', bolivia: 'BO',
  tanzania: 'TZ', laos: 'LA', kosovo: 'XK', 'ivory coast': 'CI', turkey: 'TR', 'türkiye': 'TR', uae: 'AE' });
ISO.add('XK');
const COUNTRY_LANGS = {};
(function () {
  const put = (l, cs) => cs.split(' ').forEach(c => (COUNTRY_LANGS[c] = COUNTRY_LANGS[c] || []).push(l));
  put('Arabic', 'AE BH DZ EG IQ JO KW LB LY MA OM PS QA SA SD SY TN YE MR DJ KM TD EH');
  put('French', 'FR BE CH LU MC CA MA DZ TN LB SN CI CM CD CG GA ML BF NE TG BJ HT MG RE GP MQ GF PF NC DJ KM TD GN BI RW CF YT');
  put('English', 'US GB CA AU NZ IE ZA NG GH KE JM TT SG MT BS BB UG ZW');
  put('Russian', 'RU BY KZ KG');
  put('Spanish', 'ES MX AR CO CL PE VE EC GT CU BO DO HN PY SV NI CR PA UY PR');
  put('Portuguese', 'PT BR AO MZ'); put('German', 'DE AT CH'); put('Italian', 'IT SM'); put('Turkish', 'TR');
  put('Persian', 'IR AF'); put('Hindi', 'IN'); put('Chinese', 'CN TW HK'); put('Dutch', 'NL BE'); put('Ukrainian', 'UA');
})();
const countryName = c => {
  if (!c) return t.international;
  try { return new Intl.DisplayNames([uiLocale()], { type: 'region' }).of(c) || c; } catch { return c; }
};
const langName = name => {
  const l = LANGS.find(x => x[0] === name);
  try { const s = new Intl.DisplayNames([uiLocale()], { type: 'language' }).of(l[1]); return s.charAt(0).toLocaleUpperCase() + s.slice(1); } catch { return name; }
};
const nflag = c => (S.flags ? flag(c.country) + ' ' : '');
const flag = c => (c && c.length === 2 ? String.fromCodePoint(...[...c].map(x => 0x1F1E6 + x.charCodeAt(0) - 65)) : '🌐');

/* ---------- categories (same rules as the Android app) ---------- */
const CAT_ORDER = ['News', 'Sports', 'Movies', 'Series', 'Entertainment', 'Kids', 'Anime & Animation', 'Music', 'Documentary', 'Comedy',
  'Crime & Mystery', 'Science & Tech', 'Lifestyle', 'Food & Cooking', 'Travel & Outdoor', 'Classic TV', 'Gaming', 'Business', 'Weather',
  'Local', 'Education & Culture', 'Public & Government', 'Religious', 'Shopping', 'General', 'Adult'];
const CAT_EMOJI = { News: '📰', Sports: '⚽', Movies: '🎬', Series: '📺', Kids: '🧸', Music: '🎵', Documentary: '🌍', Entertainment: '✨',
  Comedy: '😂', Lifestyle: '🏡', 'Food & Cooking': '🍳', 'Travel & Outdoor': '🏔️', 'Science & Tech': '🔬', Religious: '🙏', Business: '💼',
  'Education & Culture': '🎓', Local: '📍', Weather: '⛅', Shopping: '🛍️', 'Classic TV': '📼', 'Public & Government': '🏛️', Gaming: '🎮',
  'Anime & Animation': '🐉', 'Crime & Mystery': '🔎', Adult: '🔞' };
const CAT_RULES = [
  ['Adult', ['xxx', 'adult', 'erotic']],
  ['News', ['news', 'noticia', 'nachricht', 'actualit', 'info', 'journal', 'politic']],
  ['Weather', ['weather', 'meteo', 'wetter']],
  ['Sports', ['sport', 'deport', 'football', 'soccer', 'racing', 'fight', 'golf', 'tennis', 'fútbol', 'futbol', 'nba', 'nfl', 'wrestl']],
  ['Gaming', ['gaming', 'esport', 'video games']],
  ['Anime & Animation', ['anime', 'animation', 'cartoon']],
  ['Kids', ['kid', 'child', 'infant', 'family', 'teen', 'junior']],
  ['Movies', ['movie', 'film', 'cinema', 'cine', 'vod']],
  ['Series', ['series', 'drama', 'novela', 'sitcom', 'tv shows', 'shows']],
  ['Crime & Mystery', ['crime', 'mystery', 'true crime', 'thriller', 'horror']],
  ['Comedy', ['comedy', 'humor', 'funny']],
  ['Music', ['music', 'música', 'musique', 'musik', 'radio', 'hits', 'concert']],
  ['Documentary', ['docu', 'history', 'nature', 'wildlife', 'animal']],
  ['Science & Tech', ['science', 'tech', 'space']],
  ['Food & Cooking', ['cooking', 'food', 'cuisine', 'kitchen', 'chef']],
  ['Travel & Outdoor', ['travel', 'outdoor', 'adventure']],
  ['Lifestyle', ['lifestyle', 'home', 'fashion', 'auto', 'car', 'design', 'health', 'fitness', 'wellness']],
  ['Classic TV', ['classic', 'retro', 'vintage', 'throwback']],
  ['Business', ['business', 'finance', 'money', 'economy']],
  ['Local', ['local', 'regional']],
  ['Education & Culture', ['educat', 'culture', 'learning', 'arts']],
  ['Public & Government', ['legislat', 'public', 'government', 'parliament']],
  ['Religious', ['relig', 'faith', 'church', 'christian', 'islam', 'gospel', 'catholic', 'spiritual', 'bible', 'quran']],
  ['Shopping', ['shop', 'shopping', 'teleshop']],
  ['Entertainment', ['entertain', 'reality', 'celebrity', 'talk', 'variety', 'featured', 'tv', 'general entertainment']],
];
const NAME_RULES = [
  [/\bnews\b|noticias|nachrichten|\binfo\b|24\/7 news|\bcnn\b|\bbbc news\b|euronews|journal/, 'News'],
  [/sport|\bespn\b|football|soccer|racing|\bufc\b|golf|tennis/, 'Sports'],
  [/kids|junior|cartoon|toon|baby|nick/, 'Kids'],
  [/movie|film|cine|cinema/, 'Movies'],
  [/music|hits|\bmtv\b|radio|\bfm\b/, 'Music'],
  [/docu|history|nature|wild/, 'Documentary'],
  [/weather|meteo/, 'Weather'], [/comedy/, 'Comedy'], [/cook|food|kitchen/, 'Food & Cooking'],
];
const isAdult = s => { const l = s.toLowerCase(); return l.includes('xxx') || l === 'adult' || l.startsWith('adult '); };
const guessCat = name => { const l = name.toLowerCase(); for (const [re, c] of NAME_RULES) if (re.test(l)) return [c]; return ['General']; };
function normalizeCats(group, name) {
  const out = new Set();
  for (const p of group.split(/[;/|,]/).map(s => s.trim()).filter(Boolean)) {
    const l = p.toLowerCase();
    if (['undefined', 'general', 'other', 'uncategorized'].includes(l)) continue;
    const r = CAT_RULES.find(([, keys]) => keys.some(k => l.includes(k)));
    if (r) out.add(r[0]);
  }
  return out.size ? [...out] : guessCat(name);
}

/* ---------- M3U parsing (port of M3uParser.kt) ---------- */
const RE = {
  attr: /([A-Za-z0-9_-]+)="([^"]*)"/g, quality: /\((\d{3,4}[pi])\)/i, qualityG: /\((\d{3,4}[pi])\)/gi, bracket: /\[[^\]]*\]/g,
  parenCountry: /\(([A-Z]{2})\)/, parenCountryG: /\(([A-Z]{2})\)/g, placeholder: /\[[A-Za-z0-9_]+\]|\{[A-Za-z0-9_]+\}|%7[bB][A-Za-z0-9_]+%7[dD]/g,
  tvgCountry: /\.([a-z]{2})(@|$)/, circled: /[ⓈⒼⓎⒸⓂ]/g, tcl: /\s*-\s*TCL\b/g, geo: /\(Geo\)|\bGeo\b/g, spaces: /\s{2,}/g,
  spanish: /español|espanol|en vivo|latino|latina|telemundo|univision|canela|novelas|\bcine\b/i,
};
const cleanUrl = u => u.trim().replace(RE.placeholder, '');
function parseM3u(text, src) {
  const out = [];
  let attrs = {}, title = null, ua = null, group = null;
  for (const raw of text.split(/\r?\n/)) {
    const line = raw.trim();
    if (!line) continue;
    if (/^#EXTINF/i.test(line)) {
      let q = false, cut = -1;
      for (let i = 0; i < line.length; i++) { const c = line[i]; if (c === '"') q = !q; else if (c === ',' && !q) { cut = i; break; } }
      const head = cut >= 0 ? line.slice(0, cut) : line;
      title = cut >= 0 ? line.slice(cut + 1).trim() : '';
      attrs = {};
      for (const m of head.matchAll(RE.attr)) attrs[m[1].toLowerCase()] = m[2];
      ua = attrs['http-user-agent'] || null; group = null;
    } else if (/^#EXTVLCOPT:http-user-agent=/i.test(line)) { ua = line.split('=').slice(1).join('='); }
    else if (/^#EXTGRP:/i.test(line)) { group = line.slice(8).trim(); }
    else if (line[0] === '#') { /* other tags */ }
    else {
      if (title != null) { const c = buildChannel(line, title, attrs, group, ua, src); if (c) out.push(c); }
      title = null; attrs = {}; ua = null; group = null;
    }
  }
  return out;
}
function buildChannel(rawUrl, rawTitle, attrs, extGroup, ua, src) {
  if (!/^https?:/i.test(rawUrl)) return null;
  const lu = rawUrl.toLowerCase();
  if (lu.includes('youtube.com') || lu.includes('youtu.be') || lu.includes('twitch.tv')) return null;
  const url = cleanUrl(rawUrl);
  const geo = /Geo-blocked/i.test(rawTitle) || rawTitle.includes('Ⓖ') || /\bGeo\b/.test(rawTitle);
  const qm = rawTitle.match(RE.quality);
  let name = rawTitle.replace(RE.qualityG, '').replace(RE.bracket, '').replace(RE.circled, '').replace(RE.tcl, '')
    .replace(RE.geo, '').replace(RE.spaces, ' ').trim();
  if (!name) name = (attrs['tvg-name'] || '').trim();
  if (!name) return null;
  let group = attrs['group-title'] || extGroup || '';
  if (group.includes(':')) group = group.slice(group.lastIndexOf(':') + 1).trim();
  let country = (attrs['tvg-country'] || '').split(/[;, ]/).find(x => x.length === 2);
  country = country ? country.toUpperCase() : null;
  if (!country && attrs['tvg-id']) { const m = attrs['tvg-id'].match(RE.tvgCountry); if (m && ISO.has(m[1].toUpperCase())) country = m[1].toUpperCase(); }
  const groupCountry = COUNTRY_BY_NAME[group.replace(/^VOD /, '').trim().toLowerCase()] || null;
  if (!country && groupCountry) country = groupCountry;
  if (!country) { const m = rawTitle.match(RE.parenCountry); if (m && ISO.has(m[1])) country = m[1]; }
  name = name.replace(RE.parenCountryG, '').trim() || name;
  const cats = groupCountry && /^VOD/i.test(group) ? ['Movies'] : groupCountry ? guessCat(name) : normalizeCats(group, name);
  const logo = (attrs['tvg-logo'] || '').startsWith('http') ? attrs['tvg-logo'] : null;
  return {
    key: name.toLowerCase() + '|' + (country || ''), name, url, logo, cats, country, src: src.id, ua,
    quality: qm ? qm[1].toLowerCase() : null, geo, not247: /Not 24\/7/i.test(rawTitle), adult: isAdult(group) || isAdult(name),
    langs: src.language ? [src.language] : [],
  };
}

/* ---------- library ---------- */
const FREETV = { id: 'freetv', name: 'Free-TV', url: 'https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8' };
let ALL = [], BY_KEY = new Map(), httpOnly = 0;
const secure = location.protocol === 'https:';

const SRC_COUNT = {};
async function loadLibrary(force = false) {
  const wanted = S.langs;
  const parts = wanted.length
    ? wanted.map(l => ({ id: 'iptv-org', name: 'iptv-org', language: l, url: `https://iptv-org.github.io/iptv/languages/${LANGS.find(x => x[0] === l)[2]}.m3u` }))
    : [{ id: 'iptv-org', name: 'iptv-org', url: 'https://iptv-org.github.io/iptv/index.m3u' }];
  if (S.freetv) parts.push(FREETV);
  S.custom.forEach((c, i) => parts.push({ id: 'custom' + i, name: c.name, url: c.url, custom: true }));
  const texts = await Promise.all(parts.map(p => fetch(p.url, force ? { cache: 'reload' } : undefined).then(r => (r.ok ? r.text() : null)).catch(() => null)));
  for (const k in SRC_COUNT) delete SRC_COUNT[k];
  parts.forEach((p, i) => { if (texts[i] == null) SRC_COUNT[p.id] = -1; else SRC_COUNT[p.id] = SRC_COUNT[p.id] > 0 ? SRC_COUNT[p.id] : 0; });
  const byUrl = new Map(), seen = new Map(), merged = [];
  httpOnly = 0;
  texts.forEach((txt, i) => {
    for (const ch of parseM3u(txt || '', parts[i])) {
      const langs = ch.langs.length ? ch.langs : RE.spanish.test(ch.name) ? ['Spanish'] : (COUNTRY_LANGS[ch.country] || []);
      const ex = byUrl.get(ch.url);
      if (ex) {
        for (const l of langs) if (!ex.langs.includes(l)) ex.langs.push(l);
        if (parts[i].id !== ex.src) SRC_COUNT[parts[i].id] = Math.max(0, SRC_COUNT[parts[i].id] || 0) + 1; // also listed by this playlist
        continue;
      }
      if (wanted.length && !parts[i].custom) {
        if (!langs.some(l => wanted.includes(l))) continue;
        if (ch.country && !(COUNTRY_LANGS[ch.country] || []).some(l => wanted.includes(l))) continue;
      }
      if (secure && ch.url.startsWith('http:')) { httpOnly++; continue; }
      const n = (seen.get(ch.key) || 0) + 1; seen.set(ch.key, n);
      if (n > 1) ch.key += '#' + n;
      ch.langs = [...langs];
      byUrl.set(ch.url, ch); merged.push(ch);
      SRC_COUNT[ch.src] = Math.max(0, SRC_COUNT[ch.src] || 0) + 1;
    }
  });
  merged.sort((a, b) => a.name.localeCompare(b.name, undefined, { sensitivity: 'base' }));
  merged.forEach((c, i) => (c.num = i + 1));
  ALL = merged;
  BY_KEY = new Map(merged.map(c => [c.key, c]));
  return merged.length;
}
let visMemo = { sig: '', list: [] };
const visible = () => {
  const sig = [ALL.length, ALL[0]?.key, S.hideAdult, S.hideGeo, S.hide247, S.hideBroken, S.broken.length].join('|');
  if (visMemo.sig !== sig) {
    const dead = new Set(S.hideBroken ? S.broken : []);
    visMemo = { sig, list: ALL.filter(c => !(S.hideAdult && c.adult) && !(S.hideGeo && c.geo) && !(S.hide247 && c.not247) && !dead.has(c.key)) };
  }
  return visMemo.list;
};
const byCat = cat => visible().filter(c => c.cats.includes(cat));
const byCountry = code => visible().filter(c => (c.country || '') === code);
const keysToChannels = keys => keys.map(k => BY_KEY.get(k)).filter(Boolean);

/* ---------- rendering helpers ---------- */
const lists = [];
const reg = arr => { lists.push(arr); return lists.length - 1; };
const initials = n => {
  const w = n.replace(/[^\p{L}\p{N} ]/gu, ' ').trim().split(/\s+/).filter(Boolean);
  return (w.length > 1 ? w.slice(0, 2).map(x => x[0]).join('') : (w[0] || '?').slice(0, 2)).toUpperCase();
};
const logoHtml = c => `<div class="logo">${c.logo && c.logo.startsWith('https:')
  ? `<img loading="lazy" referrerpolicy="no-referrer" alt="" src="${esc(c.logo)}" data-ini="${esc(initials(c.name))}">`
  : `<span class="ini">${esc(initials(c.name))}</span>`}</div>`;
const card = (c, l, i) => `<button class="card f" data-l="${l}" data-i="${i}">
  ${logoHtml(c)}${S.numbers ? `<span class="num">${c.num}</span>` : ''}${S.favs.includes(c.key) ? '<span class="fav">★</span>' : ''}
  ${c.quality ? `<span class="qb">${esc(c.quality.toUpperCase())}</span>` : ''}
  <div class="name">${nflag(c)}${esc(c.name)}</div></button>`;
function row(title, chans, opts = {}) {
  if (!chans.length) return '';
  const l = reg(chans), max = opts.max || 30;
  const more = chans.length > max && opts.go ? `<button class="card f" data-go="${esc(opts.go)}"><div class="logo"><span class="ini">→</span></div><div class="name">${t.seeAll}</div></button>` : '';
  return `<section class="row"><h2>${title} <small>${chans.length}</small></h2>
    <div class="strip">${chans.slice(0, max).map((c, i) => card(c, l, i)).join('')}${more}</div></section>`;
}
function gridHtml(chans) {
  const l = reg(chans);
  return `<div class="grid" data-grid="${l}" data-shown="0"></div>`;
}
function fillGrid(el, step = 120) {
  const l = +el.dataset.grid, shown = +el.dataset.shown, chans = lists[l];
  const next = Math.min(chans.length, shown + step);
  el.insertAdjacentHTML('beforeend', chans.slice(shown, next).map((c, i) => card(c, l, shown + i)).join(''));
  el.dataset.shown = next;
  return next < chans.length;
}
const empty = (title, body) => `<div class="empty"><b>${esc(title)}</b>${esc(body || '')}</div>`;
const head = (title, sub, back = true) => `<div class="head">${back ? '<button class="back f" data-back>‹</button>' : ''}<h1>${title}</h1>${sub ? `<small>${esc(sub)}</small>` : ''}</div>`;

/* ---------- views ---------- */
const svg = d => `<svg viewBox="0 0 24 24" width="22" height="22" fill="currentColor" aria-hidden="true"><path d="${d}"/></svg>`;
const ICONS = {
  home: 'M12 3 2 11.5h3V21h6v-6h2v6h6v-9.5h3z',
  search: 'M10 3a7 7 0 0 1 5.6 11.2l5.6 5.6-1.4 1.4-5.6-5.6A7 7 0 1 1 10 3zm0 2a5 5 0 1 0 0 10 5 5 0 0 0 0-10z',
  favs: 'M12 2.5l2.9 6.1 6.6.8-4.9 4.6 1.3 6.6L12 17.3l-5.9 3.3 1.3-6.6-4.9-4.6 6.6-.8z',
  recent: 'M13 3a9 9 0 1 1-8.5 12h2.1A7 7 0 1 0 6 8.5L9 11.5H2v-7l2.6 2.6A9 9 0 0 1 13 3zm-1 4h2v5.2l4 2.4-1 1.7-5-3z',
  all: 'M3 4h18v12H3zm2 2v8h14V6zm3 12h8v2H8z',
  cats: 'M4 4h7v7H4zm9 0h7v7h-7zM4 13h7v7H4zm12.5 0a3.5 3.5 0 1 1 0 7 3.5 3.5 0 0 1 0-7z',
  countries: 'M12 2a10 10 0 1 1 0 20 10 10 0 0 1 0-20zm6.9 9a7 7 0 0 0-3.2-5.4c.6 1.5 1 3.4 1.2 5.4zM14.9 11c-.2-2.6-1-4.7-1.9-5.8V11zm-3.9 0V5.2c-.9 1.1-1.7 3.2-1.9 5.8zM7.1 11c.2-2 .6-3.9 1.2-5.4A7 7 0 0 0 5.1 11zm-2 2a7 7 0 0 0 3.2 5.4c-.6-1.5-1-3.4-1.2-5.4zm4 0c.2 2.6 1 4.7 1.9 5.8V13zm3.9 0v5.8c.9-1.1 1.7-3.2 1.9-5.8zm3.9 0c-.2 2-.6 3.9-1.2 5.4a7 7 0 0 0 3.2-5.4z',
  settings: 'M19.4 13a7.5 7.5 0 0 0 0-2l2.1-1.6-2-3.5-2.5 1a7.4 7.4 0 0 0-1.7-1L15 3h-4l-.4 2.7a7.4 7.4 0 0 0-1.7 1l-2.5-1-2 3.5L6.6 11a7.5 7.5 0 0 0 0 2l-2.1 1.6 2 3.5 2.5-1c.5.4 1.1.7 1.7 1L11 21h4l.4-2.7c.6-.3 1.2-.6 1.7-1l2.5 1 2-3.5zM13 15.5a3.5 3.5 0 1 1 0-7 3.5 3.5 0 0 1 0 7z',
};
const NAV = [['home', 'home'], ['search', 'search'], ['favs', 'favorites'], ['recent', 'recent'],
  ['all', 'all'], ['cats', 'categories'], ['countries', 'countries']];
function renderRail(active) {
  $('#rail').innerHTML = `<div class="mark"></div>` +
    NAV.map(([v, k]) => `<button class="nav f ${active === v ? 'on' : ''}" data-go="${v}" aria-label="${esc(t[k])}">${svg(ICONS[v])}<span class="tip">${esc(t[k])}</span></button>`).join('') +
    `<div class="spacer"></div><button class="nav f ${active === 'settings' ? 'on' : ''}" data-go="settings" aria-label="${esc(t.settings)}">${svg(ICONS.settings)}<span class="tip">${esc(t.settings)}</span></button>`;
}
function heroHtml(c) {
  if (!c) return '<div class="hero"></div>';
  return `<div class="hero">${logoHtml(c)}<div><h1>${esc(c.name)}</h1><div class="chips">
    <span class="chip">${flag(c.country)} ${esc(countryName(c.country))}</span>${c.cats.map(x => `<span class="chip">${esc(catName(x))}</span>`).join('')}
    ${c.quality ? `<span class="chip q">${esc(c.quality.toUpperCase())}</span>` : ''}</div>
    <div class="meta">${t.source}: ${c.src === 'freetv' ? 'Free-TV' : 'iptv-org'} · ${esc(t.hintCard)}</div></div></div>`;
}
const VIEWS = {
  home() {
    const vis = visible();
    if (!vis.length) return empty(t.nothing, t.loadFail);
    const recent = keysToChannels(S.recent), favs = keysToChannels(S.favs);
    let html = heroHtml(recent[0] || vis[0]);
    if (S.rowContinue) html += row(esc(t.continue), recent);
    if (S.rowFavs) html += row(esc(t.favRow), favs);
    if (S.country && S.rowCountry) html += row(`${flag(S.country)} ${esc(t.popularIn(countryName(S.country)))}`, byCountry(S.country), { go: 'country/' + S.country });
    for (const cat of CAT_ORDER) {
      if (cat === 'Adult' && S.hideAdult) continue;
      html += row(`${CAT_EMOJI[cat] || '📡'} ${esc(catName(cat))}`, byCat(cat), { go: 'cat/' + encodeURIComponent(cat) });
    }
    return html;
  },
  search(q = '') {
    return `<div class="search"><input id="q" class="f" type="search" autocomplete="off" placeholder="${esc(t.searchHint)}" value="${esc(q)}"></div><div id="results"></div>`;
  },
  favs() { const c = keysToChannels(S.favs); return head(esc(t.favorites), t.channels(c.length), false) + (c.length ? gridHtml(c) : empty(t.favEmpty, t.favEmptyBody)); },
  recent() { const c = keysToChannels(S.recent); return head(esc(t.recent), t.channels(c.length), false) + (c.length ? gridHtml(c) : empty(t.recentEmpty, t.recentEmptyBody)); },
  all() { const c = visible(); return head(esc(t.all), t.channels(c.length), false) + gridHtml(c); },
  cats() {
    const tiles = CAT_ORDER.filter(c => !(c === 'Adult' && S.hideAdult)).map(c => [c, byCat(c).length]).filter(x => x[1]);
    return head(esc(t.categories), '', false) + `<div class="grid" style="--card-w:230px">${tiles.map(([c, n]) =>
      `<button class="tile f" data-go="cat/${encodeURIComponent(c)}"><span class="em">${CAT_EMOJI[c] || '📡'}</span><span><b>${esc(catName(c))}</b><small>${t.channels(n)}</small></span></button>`).join('')}</div>`;
  },
  cat(c) { c = decodeURIComponent(c); const l = byCat(c); return head(`${CAT_EMOJI[c] || '📡'} ${esc(catName(c))}`, t.channels(l.length)) + gridHtml(l); },
  countries() {
    const counts = new Map();
    for (const c of visible()) counts.set(c.country || '', (counts.get(c.country || '') || 0) + 1);
    const items = [...counts].sort((a, b) => b[1] - a[1]);
    return head(esc(t.countries), '', false) + `<div class="grid" style="--card-w:230px">${items.map(([c, n]) =>
      `<button class="tile f" data-go="country/${c || '_'}"><span class="em">${flag(c)}</span><span><b>${esc(countryName(c))}</b><small>${t.channels(n)}</small></span></button>`).join('')}</div>`;
  },
  country(code) { code = code === '_' ? '' : code; const l = byCountry(code); return head(`${flag(code)} ${esc(countryName(code))}`, t.channels(l.length)) + gridHtml(l); },
  settings() {
    const sw = on => `<span class="sw ${on ? 'on' : ''}"></span>`;
    const opt = (act, label, right, sub = '') => `<button class="opt f" data-act="${esc(act)}"><span>${esc(label)}${sub ? `<small>${esc(sub)}</small>` : ''}</span>${right}</button>`;
    const tog = (key, label, sub) => opt('tog:' + key, label, sw(S[key]), sub);
    const cyc = (key, label, value, sub) => opt('cyc:' + key, label, `<span class="val">${esc(value)} ›</span>`, sub);
    const count = id => (SRC_COUNT[id] === -1 ? t.srcFailed : t.channels(SRC_COUNT[id] || 0));
    const countries = [...ISO].filter(c => c !== 'XK').map(c => [c, countryName(c)]).sort((a, b) => a[1].localeCompare(b[1]));
    const scanLabel = scan ? t.scanStop(scan.done, scan.total, scan.bad) : t.scan;
    return head(esc(t.settings), t.channels(visible().length), false) + `<div class="settings">
      <h3>${esc(t.appLang)}</h3>${Object.entries(LANG_NAMES).map(([k, n]) => opt('lang:' + k, n, sw(S.lang === k))).join('')}
      <h3>${esc(t.chLangs)}</h3>${opt('alllangs', t.allLangs, sw(!S.langs.length), t.allLangsSub)}
      ${LANGS.map(([n]) => opt('chl:' + n, langName(n), sw(S.langs.includes(n)))).join('')}
      ${httpOnly ? `<p class="note">${esc(t.httpNote(httpOnly))}</p>` : ''}
      <h3>${esc(t.secPlaylists)}</h3>
      ${opt('noop', 'iptv-org', `<span class="val">${esc(count('iptv-org'))}</span>`, t.iptvSub)}
      ${opt('tog:freetv', 'Free-TV', sw(S.freetv), S.freetv ? `${count('freetv')} · ${t.freetvSub}` : t.freetvSub)}
      ${S.custom.map((c, i) => opt('rmpl:' + i, c.name, '<span class="val">✕</span>', `${count('custom' + i)} · ${t.removeHint}`)).join('')}
      <div class="addpl"><b>${esc(t.addPlaylist)}</b><small>${esc(t.addPlaylistSub)} ${esc(t.addWarn)}</small>
        <input id="plname" class="f" placeholder="${esc(t.nameField)}"><input id="plurl" class="f" type="url" placeholder="${esc(t.urlField)} — https://…">
        <button class="opt f" data-act="addpl" style="justify-content:center">${esc(t.add)}</button></div>
      ${opt('refresh', t.refreshNow, '', t.refreshNowSub)}
      <h3>${esc(t.content)}</h3>${tog('hideAdult', t.hideAdult)}${tog('hideGeo', t.hideGeo, t.hideGeoSub)}${tog('hide247', t.hide247, t.hide247Sub)}
      ${tog('hideBroken', t.hideBroken, t.hideBrokenSub)}${opt('scan', scanLabel, '', t.scanSub)}
      ${opt('restore', t.restore, `<span class="val">${S.broken.length}</span>`, t.restoreSub(S.broken.length))}
      <label class="opt"><span>${esc(t.country)}</span><select id="country" class="f">
        <option value="">${esc(t.noPref)}</option>${countries.map(([c, n]) => `<option value="${c}" ${S.country === c ? 'selected' : ''}>${flag(c)} ${esc(n)}</option>`).join('')}</select></label>
      <h3>${esc(t.secPlayback)}</h3>${cyc('quality', t.quality, t.qualityL[S.quality])}${cyc('buffer', t.buffer, t.bufferL[S.buffer])}
      ${cyc('scale', t.scaling, t.scaleL[S.scale])}${tog('autoSkip', t.autoSkip, t.autoSkipSub)}${tog('invert', t.invert, t.invertSub)}
      ${cyc('infoTime', t.infoTime, t.seconds(S.infoTime))}${cyc('sleep', t.sleep, t.sleepL(S.sleep))}
      <h3>${esc(t.appearance)}</h3>${cyc('theme', t.theme, t.themeL[S.theme])}${cyc('uiSize', t.uiSize, t.sizeL[S.uiSize])}${cyc('cardSize', t.cardSize, t.cardL[S.cardSize])}
      ${tog('numbers', t.numbers)}${tog('flags', t.flags, t.flagsSub)}${tog('clock', t.clock, t.clockSub)}
      <h3>${esc(t.secHome)}</h3>${tog('rowContinue', t.rowContinue)}${tog('rowFavs', t.rowFavs)}${tog('rowCountry', t.rowCountry)}
      <h3>${esc(t.secStartup)}</h3>${cyc('start', t.start, t.startL[S.start])}${cyc('splash', t.splash, t.splashL[S.splash])}
      <h3>${esc(t.data)}</h3>${opt('clearRecent', t.clearHistory, `<span class="val">${S.recent.length}</span>`)}${opt('clearFavs', t.clearFavs, `<span class="val">${S.favs.length}</span>`)}
      <h3>${esc(t.about)}</h3><p class="note" style="font-size:13px">${esc(t.aboutText)} <a href="https://github.com/ybenbrai/khimyaTV" style="color:var(--accent)">github.com/ybenbrai/khimyaTV</a></p></div>`;
  },
};

let currentView = '';
function route() {
  const [name, ...rest] = (location.hash.replace(/^#\/?/, '') || 'home').split('/');
  const view = VIEWS[name] ? name : 'home';
  lists.length = 0;
  currentView = view;
  renderRail(view);
  const main = $('#main');
  main.innerHTML = VIEWS[view](...rest);
  main.scrollTop = 0;
  main.querySelectorAll('[data-grid]').forEach(setupGrid);
  if (view === 'search') setupSearch();
  if (view === 'settings') $('#country').onchange = e => { S.country = e.target.value; save('country'); };
  const first = view === 'search' ? $('#q') : main.querySelector('.card, .tile, .opt');
  if (first) first.focus({ preventScroll: true });
}
let depth = 0; // in-app navigations, so Back never leaves the app
const goBack = () => { if (depth > 0) history.back(); else if (currentView !== 'home') location.replace('#/home'); };
const go = path => { if (location.hash === '#/' + path) route(); else location.hash = '#/' + path; };

function setupGrid(el) {
  let more = fillGrid(el);
  if (!more) return;
  const sentinel = document.createElement('div');
  el.after(sentinel);
  const io = new IntersectionObserver(es => {
    if (es.some(e => e.isIntersecting)) { more = fillGrid(el); if (!more) { io.disconnect(); sentinel.remove(); } }
  }, { root: $('#main'), rootMargin: '800px' });
  io.observe(sentinel);
}
function setupSearch() {
  const q = $('#q'), out = $('#results');
  const run = () => {
    const s = q.value.trim().toLowerCase();
    lists.length = 0;
    if (!s) { out.innerHTML = empty(t.searchTitle, t.searchBody); return; }
    const hits = visible().filter(c => c.name.toLowerCase().includes(s) || c.cats.some(x => x.toLowerCase().includes(s) || catName(x).toLowerCase().includes(s))
      || (c.country && (countryName(c.country).toLowerCase().includes(s) || c.country.toLowerCase() === s)));
    out.innerHTML = hits.length ? gridHtml(hits.slice(0, 600)) : empty(t.noResults, t.noResultsBody(q.value.trim()));
    out.querySelectorAll('[data-grid]').forEach(setupGrid);
  };
  let timer; q.oninput = () => { clearTimeout(timer); timer = setTimeout(run, 180); };
  run();
}

/* ---------- favorites & recents ---------- */
function toggleFav(c) {
  const i = S.favs.indexOf(c.key);
  if (i >= 0) { S.favs.splice(i, 1); toast(t.favRemoved(c.name)); } else { S.favs.unshift(c.key); toast(t.favAdded(c.name)); }
  save('favs');
  document.querySelectorAll('.card').forEach(el => {
    const ch = chOf(el); if (!ch || ch.key !== c.key) return;
    const star = el.querySelector('.fav');
    if (S.favs.includes(c.key) && !star) el.insertAdjacentHTML('beforeend', '<span class="fav">★</span>'); else if (!S.favs.includes(c.key) && star) star.remove();
  });
  if (player.open) renderInfo();
}
function addRecent(c) { S.recent = [c.key, ...S.recent.filter(k => k !== c.key)].slice(0, 40); save('recent'); }
const chOf = el => (el && el.dataset.l != null ? (lists[+el.dataset.l] || [])[+el.dataset.i] : null);

/* ---------- player ---------- */
const player = { open: false, ch: null, list: [], hls: null, timer: null, infoTimer: null, zapDir: 0, skips: 0, num: '', numTimer: null, listSel: -1 };
const video = $('#video');

function play(ch, list, zapDir = 0) {
  if (player.ch && player.ch.key !== ch.key) S.prev = player.ch.key;
  player.ch = ch; player.list = list && list.length ? list : visible(); player.zapDir = zapDir;
  if (!zapDir) player.skips = 0;
  addRecent(ch);
  if (!player.open) {
    player.open = true; $('#player').hidden = false;
    history.pushState({ player: true, d: depth }, '');
  }
  stopStream();
  setStatus('tuning');
  renderInfo(); showInfo();
  if (!$('#plist').hidden) renderList();
  const url = ch.url;
  const native = /\.(mp4|webm|mp3|aac|ogg)(\?|$)/i.test(url) || !window.Hls || !Hls.isSupported();
  if (native) { video.src = url; }
  else {
    const hls = player.hls = new Hls({
      ...BUFFERS[S.buffer], manifestLoadingMaxRetry: 1, levelLoadingMaxRetry: 2,
      // quality follows the connection both ways; "best" starts at the top instead of ramping up
      abrEwmaDefaultEstimate: S.quality === 'best' ? 50e6 : 5e5,
    });
    player.pick = -1;
    hls.on(Hls.Events.MANIFEST_PARSED, () => {
      if (S.quality !== 'saver') return;
      let cap = -1; hls.levels.forEach((l, i) => { if (!l.height || l.height <= 720) cap = i; });
      hls.autoLevelCapping = cap;
    });
    hls.on(Hls.Events.LEVEL_SWITCHED, (_, d) => { player.height = hls.levels[d.level]?.height || 0; const q = $('#pinfo .chip.q'); if (q && player.height) q.textContent = player.height + 'P'; });
    let recovered = false;
    hls.on(Hls.Events.ERROR, (_, d) => {
      if (!d.fatal) return;
      if (d.type === Hls.ErrorTypes.MEDIA_ERROR && !recovered) { recovered = true; hls.recoverMediaError(); return; }
      if (d.details === 'manifestParsingError' && player.hls === hls) { stopStream(); video.src = url; startPlayback(); return; }
      fail();
    });
    hls.loadSource(url); hls.attachMedia(video);
  }
  startPlayback();
}
const BUFFERS = {
  low: { maxBufferLength: 8, liveSyncDurationCount: 2, backBufferLength: 10 },
  normal: { maxBufferLength: 20, liveSyncDurationCount: 3, backBufferLength: 30 },
  large: { maxBufferLength: 60, liveSyncDurationCount: 5, backBufferLength: 60 },
};
function startPlayback() {
  clearTimeout(player.timer);
  player.timer = setTimeout(() => { if (video.readyState < 3) fail(); }, 15000);
  video.muted = false;
  video.play().catch(err => {
    if (err && err.name === 'NotAllowedError') { video.muted = true; video.play().catch(() => {}); toast(t.tapSound, 4000); }
  });
}
function stopStream() {
  clearTimeout(player.timer);
  if (player.hls) { player.hls.destroy(); player.hls = null; }
  video.removeAttribute('src'); video.load();
}
function fail() {
  if (!player.open) return;
  stopStream();
  const ch = player.ch;
  if (!S.broken.includes(ch.key)) { S.broken.push(ch.key); save('broken'); }
  setStatus('offline');
  if (S.autoSkip && player.zapDir && player.skips < 12) {
    player.skips++;
    setTimeout(() => { if (player.ch === ch && player.open) zap(player.zapDir); }, 1400);
  }
}
function setStatus(s) {
  player.status = s;
  const c = player.ch, box = $('#pstatus');
  if (s === 'tuning') box.innerHTML = `<div class="box"><div class="spin"></div>${esc(t.tuning(c.name))}</div>`;
  else if (s === 'offline') box.innerHTML = `<div class="box"><b>${esc(t.unavailable(c.name))}</b><small>${esc(t.unavailableWhy)}</small>${S.autoSkip && player.zapDir && player.skips < 12 ? `<small>${esc(t.skipping)}</small>` : ''}</div>`;
  else box.innerHTML = '';
  const live = $('#pinfo .live');
  if (live) live.outerHTML = liveHtml();
}
const liveHtml = () => {
  const s = player.status;
  return s === 'playing' ? `<span class="live"><i></i>${t.live}</span>` : s === 'offline' ? `<span class="live o"><i></i>${t.offline}</span>` : `<span class="live c"><i></i>${t.connecting}</span>`;
};
video.addEventListener('playing', () => {
  clearTimeout(player.timer); player.skips = 0; player.zapDir = 0; setStatus('playing');
  const i = S.broken.indexOf(player.ch.key); if (i >= 0) { S.broken.splice(i, 1); save('broken'); }
});
video.addEventListener('error', () => { if (video.getAttribute('src')) fail(); });

function renderInfo() {
  const c = player.ch; if (!c) return;
  const idx = player.list.indexOf(c);
  $('#pinfo').innerHTML = `${logoHtml(c)}<div class="grow"><h2>${S.numbers ? `<span style="color:var(--faint)">${c.num}</span> ` : ''}${esc(c.name)}</h2>
    <div class="chips">${liveHtml()}<span class="chip">${flag(c.country)} ${esc(countryName(c.country))}</span>${c.cats.map(x => `<span class="chip">${esc(catName(x))}</span>`).join('')}
    ${c.quality ? `<span class="chip q">${esc(c.quality.toUpperCase())}</span>` : ''}${idx >= 0 ? `<span class="chip">${idx + 1} / ${player.list.length}</span>` : ''}</div>
    <div class="meta">${esc(t.playerHints)}</div></div>
    <div class="btns"><button data-p="list" title="☰">☰</button><button data-p="q" title="${esc(t.qualityMenu)}">⚙</button><button data-p="fav">${S.favs.includes(c.key) ? '★' : '☆'}</button><button data-p="fs">⛶</button><button data-p="close">✕</button></div>`;
}
function showInfo(ms = S.infoTime * 1000) {
  const el = $('#pinfo'); el.classList.remove('off'); $('#player').classList.add('ui');
  clearTimeout(player.infoTimer);
  player.infoTimer = setTimeout(() => { if ($('#plist').hidden && $('#pq').hidden) { el.classList.add('off'); $('#player').classList.remove('ui'); } }, ms);
}
function zap(dir) {
  const l = player.list; if (!l.length) return;
  let i = l.indexOf(player.ch); i = i < 0 ? 0 : (i + dir + l.length) % l.length;
  play(l[i], l, dir);
}
function closePlayer(fromPop = false) {
  if (!player.open) return;
  player.open = false; stopStream(); $('#player').hidden = true; $('#plist').hidden = true; $('#pq').hidden = true;
  if (document.fullscreenElement) document.exitFullscreen().catch(() => {});
  if (!fromPop && history.state && history.state.player) history.back();
  if (currentView === 'home' || currentView === 'recent') route();
}
function renderList() {
  const el = $('#plist'), l = player.list;
  if (player.listSel < 0 || player.listSel >= l.length) player.listSel = Math.max(0, l.indexOf(player.ch));
  el.innerHTML = `<h3>${t.channels(l.length)}</h3>` + l.map((c, i) => `<button class="li ${c === player.ch ? 'cur' : ''} ${i === player.listSel ? 'sel' : ''}" data-li="${i}">
    <span class="n">${S.numbers ? c.num : ''}</span>${logoHtml(c)}<span class="t">${nflag(c)}${esc(c.name)}</span></button>`).join('');
  el.querySelector('.sel')?.scrollIntoView({ block: 'center' });
}
function toggleList(show = $('#plist').hidden) {
  $('#plist').hidden = !show;
  if (show) { player.listSel = -1; renderList(); showInfo(1e9); } else showInfo();
}
function moveListSel(d) {
  const el = $('#plist'), n = player.list.length; if (!n) return;
  el.querySelector('.sel')?.classList.remove('sel');
  player.listSel = (player.listSel + d + n) % n;
  const b = el.querySelector(`[data-li="${player.listSel}"]`); b.classList.add('sel'); b.scrollIntoView({ block: 'nearest' });
}
function numberKey(d) {
  player.num += d;
  clearTimeout(player.numTimer);
  const box = $('#pnum'); box.hidden = false; box.textContent = player.num;
  player.numTimer = setTimeout(() => {
    const n = player.num; player.num = ''; box.hidden = true;
    if (n === '0') {
      const p = S.prev && BY_KEY.get(S.prev);
      if (p) play(p, player.list); else toast(t.noPrevious);
      return;
    }
    const c = ALL[+n - 1];
    if (c) play(c, player.list); else toast(t.noChannel(n));
  }, player.num === '0' ? 900 : 1500);
}
/* in-player quality menu (same as the TV app's ▶ panel) */
function toggleQuality(show = $('#pq').hidden) {
  const el = $('#pq'), hls = player.hls;
  if (show && (!hls || hls.levels.length < 2)) { showInfo(); return; }
  el.hidden = !show;
  if (!show) { showInfo(); return; }
  player.qOpts = [-1, ...hls.levels.map((l, i) => i).reverse()];
  player.qSel = Math.max(0, player.qOpts.indexOf(player.pick));
  renderQuality(); showInfo(1e9);
}
function renderQuality() {
  const hls = player.hls;
  $('#pq').innerHTML = `<h3>${esc(t.qualityMenu)}</h3>` + player.qOpts.map((lv, i) => {
    const l = hls.levels[lv];
    const name = lv < 0 ? t.qualityAuto : l.height ? `${l.height}p${l.height >= 720 ? ' HD' : ''}` : `${Math.round(l.bitrate / 1000)} kb/s`;
    const rate = lv < 0 ? '' : `${(l.bitrate / 1e6).toFixed(1)} Mb/s`;
    return `<button class="li ${i === player.qSel ? 'sel' : ''} ${lv === player.pick ? 'cur' : ''}" data-q="${i}"><span class="t">${esc(name)}${lv === player.pick ? ' ✓' : ''}</span><span class="n" style="margin-inline-start:auto;width:auto">${rate}</span></button>`;
  }).join('');
}
function pickQuality(i) {
  const lv = player.qOpts[i]; if (lv == null || !player.hls) return;
  player.pick = lv; player.hls.currentLevel = lv; // -1 = automatic
  toggleQuality(false);
}
function toggleFs() {
  if (document.fullscreenElement) document.exitFullscreen().catch(() => {});
  else $('#player').requestFullscreen?.().catch(() => {});
}

/* ---------- spatial navigation (arrow keys / TV remote) ---------- */
function isShown(el) { const r = el.getBoundingClientRect(); return r.width > 0 && r.height > 0; }
function moveFocus(dir) {
  const cur = document.activeElement;
  const cands = [...document.querySelectorAll('#app .f')].filter(isShown);
  if (!cands.length) return;
  if (!cur || !cands.includes(cur)) { (document.querySelector('#main .f') || cands[0]).focus(); return; }
  const r = cur.getBoundingClientRect(), cx = r.left + r.width / 2, cy = r.top + r.height / 2;
  let best = null, bestScore = Infinity;
  const vertical = dir === 'up' || dir === 'down', zone = el => !!el.closest('#rail');
  for (const el of cands) {
    if (el === cur || (vertical && zone(el) !== zone(cur))) continue;
    const e = el.getBoundingClientRect(), ex = e.left + e.width / 2, ey = e.top + e.height / 2;
    const dx = ex - cx, dy = ey - cy;
    let primary, ortho;
    if (dir === 'left') { if (e.right > r.left + 4 || dx >= 0) continue; primary = -dx; ortho = Math.abs(dy); }
    else if (dir === 'right') { if (e.left < r.right - 4 || dx <= 0) continue; primary = dx; ortho = Math.abs(dy); }
    else if (dir === 'up') { if (e.bottom > r.top + 4 || dy >= 0) continue; primary = -dy; ortho = Math.abs(dx); }
    else { if (e.top < r.bottom - 4 || dy <= 0) continue; primary = dy; ortho = Math.abs(dx); }
    const score = primary + ortho * (vertical ? 1 : 4);
    if (score < bestScore) { bestScore = score; best = el; }
  }
  if (best) { best.focus({ preventScroll: true }); best.scrollIntoView({ block: 'nearest', inline: 'nearest', behavior: 'smooth' }); }
}

/* ---------- input ---------- */
const BACK_KEYS = ['Escape', 'Backspace', 'BrowserBack', 'GoBack'];
document.addEventListener('keydown', e => {
  const k = e.key, typing = e.target.tagName === 'INPUT' || e.target.tagName === 'SELECT';
  const back = BACK_KEYS.includes(k) || e.keyCode === 461 || e.keyCode === 10009;
  if (player.open) {
    if (video.muted && player.status === 'playing') video.muted = false;
    const listOpen = !$('#plist').hidden, qOpen = !$('#pq').hidden;
    const rtl = document.documentElement.dir === 'rtl', listKey = rtl ? 'ArrowRight' : 'ArrowLeft', qKey = rtl ? 'ArrowLeft' : 'ArrowRight';
    if (/^[0-9]$/.test(k)) { numberKey(k); e.preventDefault(); return; }
    if (back) { if (listOpen) toggleList(false); else if (qOpen) toggleQuality(false); else closePlayer(); e.preventDefault(); return; }
    if (qOpen) {
      const n = player.qOpts.length;
      if (k === 'ArrowUp' || k === 'ArrowDown') { player.qSel = (player.qSel + (k === 'ArrowUp' ? -1 : 1) + n) % n; renderQuality(); }
      else if (k === 'Enter') pickQuality(player.qSel);
      else if (k === 'ArrowRight' || k === 'ArrowLeft') toggleQuality(false);
      else return;
      e.preventDefault(); return;
    }
    if (listOpen) {
      if (k === 'ArrowUp') moveListSel(-1); else if (k === 'ArrowDown') moveListSel(1);
      else if (k === 'Enter') { const c = player.list[player.listSel]; if (c) play(c, player.list); }
      else if (k === 'ArrowRight' || k === 'ArrowLeft') toggleList(false);
      else return;
      e.preventDefault(); return;
    }
    if (k === 'ArrowUp') zap(S.invert ? 1 : -1); else if (k === 'ArrowDown') zap(S.invert ? -1 : 1);
    else if (k === listKey || k === 'Enter' || k === 'ContextMenu') toggleList(true);
    else if (k === qKey) toggleQuality(true);
    else if (k === 'i') showInfo();
    else if (k === 's' || k === 'S' || k === '*') toggleFav(player.ch);
    else if (k === 'f' || k === 'F') toggleFs();
    else if (k === 'm' || k === 'M') { video.muted = !video.muted; }
    else if (k === ' ') { video.paused ? video.play() : video.pause(); }
    else return;
    e.preventDefault(); return;
  }
  if (typing) {
    if (k === 'ArrowDown' || k === 'ArrowUp') { moveFocus(k === 'ArrowDown' ? 'down' : 'up'); e.preventDefault(); }
    else if (k === 'Escape') e.target.blur();
    return;
  }
  const dirs = { ArrowLeft: 'left', ArrowRight: 'right', ArrowUp: 'up', ArrowDown: 'down' };
  if (dirs[k]) { moveFocus(dirs[k]); e.preventDefault(); return; }
  if (back) { goBack(); e.preventDefault(); return; }
  if (k === 'Enter' && e.target.matches('button.f')) { e.target.click(); e.preventDefault(); return; }
  if ((k === 's' || k === 'S' || k === '*') && chOf(document.activeElement)) { toggleFav(chOf(document.activeElement)); e.preventDefault(); return; }
  if (k === '/') { go('search'); e.preventDefault(); }
});

document.addEventListener('click', e => {
  const b = e.target.closest('button, [data-back]'); if (!b) return;
  if (b.dataset.back != null) { goBack(); return; }
  if (b.dataset.go) { go(b.dataset.go); return; }
  if (b.dataset.l != null) { const c = chOf(b); if (c) play(c, lists[+b.dataset.l]); return; }
  if (b.dataset.li != null) { play(player.list[+b.dataset.li], player.list); return; }
  if (b.dataset.q != null) { pickQuality(+b.dataset.q); return; }
  if (b.dataset.p) {
    const p = b.dataset.p;
    if (p === 'close') closePlayer(); else if (p === 'fav') toggleFav(player.ch); else if (p === 'fs') toggleFs(); else if (p === 'list') toggleList(); else if (p === 'q') toggleQuality();
    return;
  }
  if (b.dataset.act) settingsAction(b.dataset.act);
});
document.addEventListener('contextmenu', e => { const el = e.target.closest('.card'); const c = chOf(el); if (c) { e.preventDefault(); toggleFav(c); } });
document.addEventListener('focusin', e => {
  if (currentView !== 'home') return;
  const c = chOf(e.target);
  if (c) { const h = document.querySelector('.hero'); if (h) h.outerHTML = heroHtml(c); }
});
document.addEventListener('error', e => {
  const img = e.target;
  if (img.tagName === 'IMG' && img.dataset.ini != null) img.outerHTML = `<span class="ini">${esc(img.dataset.ini)}</span>`;
}, true);
$('#player').addEventListener('mousemove', () => showInfo(3000));
$('#player').addEventListener('click', e => { if (e.target === video && video.muted) video.muted = false; });
video.addEventListener('dblclick', toggleFs);
window.addEventListener('popstate', () => { if (player.open) closePlayer(true); });
window.addEventListener('hashchange', () => { depth = Math.max(0, depth + (history.state && history.state.d < depth ? -1 : 1)); history.replaceState({ d: depth }, ''); route(); });

/* ---------- settings ---------- */
let scan = null, sleepTimer = null;
async function reloadLibrary(force = false) {
  toast(t.loading, 60000);
  const n = await loadLibrary(force);
  toast(t.loaded(n));
}
async function settingsAction(a) {
  const i = a.indexOf(':'), k = i < 0 ? a : a.slice(0, i), v = i < 0 ? '' : a.slice(i + 1);
  if (k === 'noop') return;
  if (k === 'lang') { S.lang = v; save('lang'); applyLang(); route(); return; }
  if (k === 'tog') {
    S[v] = !S[v]; save(v);
    if (v === 'freetv') await reloadLibrary();
    applyPrefs();
  } else if (k === 'cyc') {
    const opts = CHOICES[v]; S[v] = opts[(opts.indexOf(S[v]) + 1) % opts.length];
    if (v === 'sleep') setSleep(S.sleep); else save(v);
    applyPrefs();
  } else if (k === 'clearRecent') { S.recent = []; save('recent'); toast(t.cleared); }
  else if (k === 'clearFavs') { S.favs = []; save('favs'); toast(t.cleared); }
  else if (k === 'restore') { S.broken = []; save('broken'); toast(t.restored); }
  else if (k === 'refresh') await reloadLibrary(true);
  else if (k === 'scan') { runScan(); return; }
  else if (k === 'rmpl') {
    const c = S.custom[+v]; if (!c || !confirm(t.confirmRemove(c.name))) return;
    S.custom.splice(+v, 1); save('custom'); await reloadLibrary();
  } else if (k === 'addpl') {
    const url = $('#plurl').value.trim(), name = $('#plname').value.trim() || url.replace(/^https?:\/\//, '').split('/')[0];
    if (!/^https?:\/\/\S+$/i.test(url)) { $('#plurl').focus(); return; }
    if (S.custom.some(c => c.url === url)) { toast(t.playlistExists); return; }
    toast(t.loading, 60000);
    const ok = await fetch(url).then(r => r.ok && r.text()).then(txt => !!txt && txt.includes('#EXTINF')).catch(() => false);
    if (!ok) { toast(t.playlistFail, 4000); return; }
    S.custom.push({ name, url }); save('custom');
    await loadLibrary(); toast(t.playlistAdded);
  } else if (k === 'alllangs' || k === 'chl') {
    if (k === 'alllangs') S.langs = S.langs.length ? [] : ['Arabic', 'French', 'English'];
    else S.langs = S.langs.includes(v) ? S.langs.filter(x => x !== v) : [...S.langs, v];
    save('langs');
    await reloadLibrary();
  }
  refreshSettings(a);
}
/* redraw the settings page in place, keeping scroll position and focus */
function refreshSettings(act) {
  if (currentView !== 'settings') return;
  const main = $('#main'), top = main.scrollTop;
  const focusedAct = act || document.activeElement?.dataset?.act;
  route();
  main.scrollTop = top;
  if (focusedAct) document.querySelector(`[data-act="${CSS.escape(focusedAct)}"]`)?.focus({ preventScroll: true });
}
function setSleep(min) {
  clearTimeout(sleepTimer); S.sleep = min;
  if (!min) { toast(t.sleepOff); return; }
  toast(t.sleepSet(min));
  sleepTimer = setTimeout(() => { S.sleep = 0; closePlayer(); toast(t.sleepEnded, 8000); }, min * 60000);
}
/* Tests streams the way the player loads them: if the browser can't fetch it, it can't play it either. */
async function probe(url) {
  const ac = new AbortController(), timer = setTimeout(() => ac.abort(), 8000);
  try { const r = await fetch(url, { signal: ac.signal, cache: 'no-store' }); const ok = r.ok; ac.abort(); return ok; }
  catch { return false; } finally { clearTimeout(timer); }
}
async function runScan() {
  if (scan) { scan.stop = true; return; }
  const list = visible().slice();
  scan = { done: 0, total: list.length, bad: 0, stop: false };
  const paint = () => { const b = document.querySelector('[data-act="scan"] span'); if (b && scan) b.firstChild.textContent = t.scanStop(scan.done, scan.total, scan.bad); };
  paint();
  let next = 0;
  const dead = [];
  const worker = async () => {
    while (!scan.stop && next < list.length) {
      const c = list[next++];
      if (!(await probe(c.url))) { scan.bad++; dead.push(c.key); }
      scan.done++; if (scan.done % 5 === 0) paint();
    }
  };
  await Promise.all(Array.from({ length: 24 }, worker));
  const s = scan; scan = null;
  for (const key of dead) if (!S.broken.includes(key)) S.broken.push(key);
  save('broken');
  toast(s.stop ? t.scanCancelled : t.scanDone(s.bad), 4000);
  refreshSettings('scan');
}
const SIZES = { compact: 0.9, normal: 1, large: 1.15 }, CARDS = { small: '150px', medium: '176px', large: '215px' };
function applyPrefs() {
  const r = document.documentElement.style, [bg, surface, surfaceHi, accent] = THEMES[S.theme] || THEMES.khimya;
  r.setProperty('--bg', bg); r.setProperty('--surface', surface); r.setProperty('--surface-hi', surfaceHi); r.setProperty('--accent', accent);
  r.setProperty('--card-base', CARDS[S.cardSize] || CARDS.medium);
  $('#app').style.zoom = SIZES[S.uiSize] || 1;
  document.querySelector('meta[name=theme-color]').content = bg;
  video.style.objectFit = { fit: 'contain', fill: 'fill', zoom: 'cover' }[S.scale] || 'contain';
  const clock = $('#clock'); if (clock) clock.hidden = !S.clock;
}

/* ---------- misc ---------- */
let toastTimer;
function toast(msg, ms = 2600) {
  const el = $('#toast'); el.textContent = msg; el.hidden = false;
  clearTimeout(toastTimer); toastTimer = setTimeout(() => (el.hidden = true), ms);
}
function applyLang() {
  t = T[S.lang] || T.en;
  const rtl = S.lang === 'ar' || S.lang === 'darija';
  document.documentElement.lang = S.lang === 'darija' ? 'ar-MA' : S.lang;
  document.documentElement.dir = rtl ? 'rtl' : 'ltr';
  $('#splash .tag').textContent = t.tagline;
}
function tickClock() {
  let el = $('#clock');
  if (!el) { el = document.createElement('div'); el.id = 'clock'; document.body.appendChild(el); }
  el.hidden = !S.clock;
  el.textContent = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', hour12: false });
}

(async function start() {
  history.replaceState({ d: 0 }, '');
  applyLang();
  applyPrefs();
  const t0 = Date.now();
  if (S.splash === 'off') $('#splash').remove(); else if (S.splash === 'full') $('#splash').classList.add('full');
  tickClock(); setInterval(tickClock, 15000);
  try { await loadLibrary(); } catch (e) { console.error(e); }
  if (!S.country || !ALL.some(c => c.country === S.country)) {
    const counts = {}; for (const c of keysToChannels(S.recent)) if (c.country) counts[c.country] = (counts[c.country] || 0) + 1;
    S.country = Object.keys(counts).sort((a, b) => counts[b] - counts[a])[0] || (ALL.some(c => c.country === S.country) ? S.country : '');
  }
  if (!location.hash && (S.start === 'favs' || S.start === 'all')) history.replaceState({ d: 0 }, '', '#/' + S.start);
  route();
  const last = S.start === 'last' && BY_KEY.get(S.recent[0]);
  if (last) play(last, keysToChannels(S.recent));
  const splash = $('#splash');
  if (splash) setTimeout(() => { splash.classList.add('out'); setTimeout(() => splash.remove(), 500); }, Math.max(0, (S.splash === 'full' ? 1800 : 0) - (Date.now() - t0)));
})();
