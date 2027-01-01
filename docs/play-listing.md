# Play store listing: the checked text for 11 languages

The title, short description and full description for each of the app's 11 languages, checked against Play's length limits and against the app on `main` at `67af6478` (Codex audit item AD36). The text inside each block is ready to paste. Entering it in Play Console (Grow users → Store presence → Store listings, «Add translation» for the other languages) is Danylo's or the coordinator's step and is not part of this document: look at Publishing overview first, so a listing change does not join or restart a running review. The phone pictures are in [store-listing.md](store-listing.md); the state of the Play frames is under [Screenshots](#screenshots) below.

## Where each text comes from

- **en-US, uk, ru:** the listing Danylo approved on 28.11 (`_coordination/launch-2026-11/listing-2026-11-28.md`). The en-US full description is the text uploaded on 20.11 (`_coordination/closed-test-2026-11/play-full-description-2026-11-20.txt`) with the 28.11 first sentence. The audit's ASO rewrite of these three (other short lines and opening paragraphs) is not used: Danylo approved the 28.11 title and short line, and ASO itself proposes its en-US line as a later store-listing experiment. Its factual corrections are carried over as the fixes below.
- **ar, de, es, fr, ja, pl, pt-BR, tr:** the ASO revision of 01.12 (`qa-results/codex-audit-2026-12-01/ASO.md`, «Готовые поля и лимиты»). It is the 01.12 translation (`listing-translations-2026-12-01.md`) word for word except the title, the short description and the first paragraph, which it rewrote for the terms Play suggests in each country. Chosen because it is the later of the two, the audit row asks to combine ASO with the translations, and both pass every check. Titles that differ from the plain translation: ar «TierYourLife: قوائم التصنيف» → «TierYourLife: تير ليست»; de «TierYourLife: Tierlisten» → «TierYourLife: Tier List Maker»; fr «TierYourLife : tier lists» → «TierYourLife : ma tier list»; pl «TierYourLife: twórz tier listy» → «TierYourLife: moja tier lista»; tr «TierYourLife: Sıralama Listesi» → «TierYourLife: Tier List».
- **Remaining difference:** en-US, uk and ru are longer, with headed sections and the section names; the eight others say the same things in shorter prose. One small gap is left as it is: the ASO opening paragraphs for de, es, fr, pt-BR and tr no longer mention adding or removing tiers. It is an omission, not a wrong claim.

## Checks

Counts are Unicode code points (Python `len`), as Play counts them, with spaces and LF line breaks, of the text between the fences only. Limits: title 30, short description 80, full description 4000.

| Locale | Title | Short | Full | Four game names = app | Claims | Text from |
|---|---:|---:|---:|---|---|---|
| en-US | 29/30 | 74/80 | 2657/4000 | yes | pass | 28.11, 3 fixes |
| uk | 29/30 | 68/80 | 2734/4000 | yes | pass | 28.11, 3 fixes |
| ru | 29/30 | 64/80 | 2753/4000 | yes | pass | 28.11, 3 fixes |
| ar | 22/30 | 79/80 | 1366/4000 | yes | pass | ASO 01.12 |
| de | 29/30 | 74/80 | 1852/4000 | yes | pass | ASO 01.12 |
| es | 29/30 | 79/80 | 1776/4000 | yes | pass | ASO 01.12 |
| fr | 27/30 | 78/80 | 1902/4000 | yes | pass | ASO 01.12 |
| ja | 21/30 | 31/80 | 844/4000 | yes | pass | ASO 01.12 |
| pl | 29/30 | 75/80 | 1680/4000 | yes | pass | ASO 01.12 |
| pt-BR | 29/30 | 79/80 | 1688/4000 | yes | pass | ASO 01.12 |
| tr | 23/30 | 80/80 | 1743/4000 | yes | pass | ASO 01.12 |

Every locale also passes: no price, «free» or «no ads» wording in the title or short description; «no ads» once in the full description, as a plain fact; 11 languages, light and dark themes; the photo-credits line; the TMDB line in TMDB's exact English wording.

## Fixes made to the texts

All three are in en-US, uk and ru (the eight others already said it right):

1. **Losers stay / «Ніхто не вибуває» / «Никто не выбывает».** «Everyone plays every round» is not quite true: with an odd number of cards one card sits a round out. Now: cards keep playing round after round, even after a loss (nobody is knocked out).
2. **Rankings.** «Rankings holds every version of the list» promised private copies too. Now: the versions people have shared.
3. **Guest lists and sign-in.** «Lists stay on your phone until you sign in» suggested they move by themselves. Now: they stay on the phone, and on Google sign-in you choose whether to move them into the account. Added one sentence that publishing, likes and pictures from links need sign-in, as the eight others say.

Exact before/after:

- en-US: «• Losers stay: everyone plays every round, the steadiest way to fill tiers.» → «• Losers stay: cards keep playing round after round, even after a loss, the steadiest way to fill tiers.»
- en-US: «Rankings holds every version of the list:» → «Rankings holds the versions people have shared:»
- en-US: «You can also start without an account: lists stay on your phone until you sign in.» → «You can also start without an account: your lists stay on your phone, and when you sign in with Google you choose whether to move them into your account. Publishing, likes and pictures from links need sign-in.»
- uk: «• «Ніхто не вибуває»: усі грають у кожному колі, це найрівніший спосіб заповнити рівні.» → «• «Ніхто не вибуває»: картки грають коло за колом навіть після поразки, це найрівніший спосіб заповнити рівні.»
- uk: «У «Рейтингах» зібрані всі версії списку:» → «У «Рейтингах» зібрані версії списку, якими поділилися:»
- uk: «Можна почати й без акаунта: списки зберігаються на телефоні, доки ви не ввійдете.» → «Можна почати й без акаунта: списки зберігаються на телефоні, а коли ви ввійдете через Google, то самі вирішите, чи перенести їх в акаунт. Для публікації, вподобайок і картинок за посиланням потрібно ввійти.»
- ru: «• «Никто не выбывает»: все играют в каждом круге, это самый ровный способ заполнить уровни.» → «• «Никто не выбывает»: карточки играют круг за кругом даже после поражения, это самый ровный способ заполнить уровни.»
- ru: «В «Рейтингах» собраны все версии списка:» → «В «Рейтингах» собраны версии списка, которыми поделились:»
- ru: «Можно начать и без аккаунта: списки хранятся на телефоне, пока вы не войдёте.» → «Можно начать и без аккаунта: списки хранятся на телефоне, а когда вы войдёте через Google, то сами решите, переносить ли их в аккаунт. Для публикации, лайков и картинок по ссылке нужно войти.»

## The text, per locale

### en-US · English (United States)

Title (29/30)

```
TierYourLife: Tier List Maker
```

Short description (74/80)

```
Rank anime, games, movies and more from S to D. Can't decide? Duel it out.
```

Full description (2657/4000)

```
TierYourLife is a tier list maker for anime, games, movies, music and food, with no ads. Rank anything: drag cards into tiers from S to D, settle hard calls with quick duels, and see how other people rank the same list.

MAKE A TIER LIST IN A MINUTE
• Start a board and drag cards into S, A, B, C and D.
• Add or remove tiers when five rows aren't the right fit.
• Prefer a top 10 list? Switch to a ranked list: one column, top to bottom, no tiers.
• Type a name and pick a picture for the card: films, series, anime, games, books, people, plants and animals.
• Or use any picture of your own: upload a photo from your phone or paste a picture link.

CAN'T DECIDE? DUEL IT OUT
Turn any list into a game of "this or that". Two cards meet, you tap the one you like more, and the tiers fill themselves.
• Smart asks only about cards that could still change tier, so you finish in far fewer duels.
• King of the hill: the winner stays and meets the next card.
• Bracket: pairs play until one card is left.
• Losers stay: cards keep playing round after round, even after a loss, the steadiest way to fill tiers.
Leave in the middle and pick the game up later.

SEE HOW OTHERS RANK IT
Open someone's tier list and rank the same cards your way. Rankings holds the versions people have shared: switch between the author's rows, yours and other people's, and like the ones you agree with.

FIND TIER LISTS BY TOPIC
Browse the community by section: Anime, Film & TV, Games, Music, Books, Food, Sport, People and more. Each section has topics, so food lists sit under Fruit, Desserts or Cheese and you find the argument you came for. Follow a section, a topic or a person, and their new lists come to you first. Anything you'd rather not see, you can hide or report.

SHARE YOUR RANKING
• Publish a list with a cover: your own photo, one card's picture, or a collage.
• Share your tier list as an image.

ON YOUR PHONE AND ON THE WEB
Sign in and your lists follow you to a new phone and to the website, tieryourlife.com. A list you started on one picks up on the other. You can also start without an account: your lists stay on your phone, and when you sign in with Google you choose whether to move them into your account. Publishing, likes and pictures from links need sign-in.

Light and dark themes. 11 languages: English, Arabic, French, German, Japanese, Polish, Portuguese (Brazil), Russian, Spanish, Turkish and Ukrainian.

A tier list maker for everything you care about: rank your favorite movies, games, anime, albums, foods and places.

Photo credits: tieryourlife.com/store-credits

This product uses the TMDB API but is not endorsed or certified by TMDB.
```

### uk · Ukrainian

Title (29/30)

```
TierYourLife: створи тір-лист
```

Short description (68/80)

```
Тір-лист аніме, ігор, фільмів і чого завгодно: від S до D, з дуелями
```

Full description (2734/4000)

```
TierYourLife — це конструктор тір-листів (tier list) для аніме, ігор, фільмів, музики та їжі, без реклами. Розкладайте що завгодно: перетягуйте картки по рівнях від S до D, вирішуйте складні пари у швидких дуелях і дивіться, як той самий список розклали інші.

ТІР-ЛИСТ ЗА ХВИЛИНУ
• Створіть дошку й перетягніть картки в S, A, B, C і D.
• Додавайте або прибирайте рівні, якщо п'ять рядків вам не підходять.
• Хочете топ-10? Увімкніть «Список за місцями»: один стовпчик згори донизу, без рівнів.
• Введіть назву й виберіть картинку для картки: фільми, серіали, аніме, ігри, книжки, люди, рослини й тварини.
• Або візьміть власну картинку: завантажте фото з телефона чи вставте посилання.

НЕ МОЖЕТЕ ВИБРАТИ? ВЛАШТУЙТЕ ДУЕЛЬ
Будь-який список стає грою «це чи те». Зустрічаються дві картки, ви торкаєтеся тієї, що подобається більше, і рівні заповнюються самі.
• «Розумний вибір» питає лише про картки, які ще можуть змінити рівень, тож дуелей потрібно значно менше.
• «Цар гори»: переможець лишається й зустрічає наступну картку.
• «Турнірна сітка»: пари грають, доки не лишиться одна картка.
• «Ніхто не вибуває»: картки грають коло за колом навіть після поразки, це найрівніший спосіб заповнити рівні.
Гру можна покинути посередині й продовжити пізніше.

ДИВІТЬСЯ, ЯК РОЗКЛАЛИ ІНШІ
Відкрийте чужий тір-лист і розкладіть ті самі картки по-своєму. У «Рейтингах» зібрані версії списку, якими поділилися: перемикайтеся між рядами автора, своїми та чужими й ставте вподобайки тим, з якими згодні.

ТІР-ЛИСТИ ЗА ТЕМАМИ
Гортайте спільноту за розділами: аніме, фільми й серіали, ігри, музика, книжки, їжа, спорт, люди та інші. У кожному розділі є теми, тож ви швидко знайдете суперечку, заради якої прийшли. Стежте за розділом, темою чи людиною, і їхні нові списки з'являться у вас першими. Те, чого не хочете бачити, можна сховати або поскаржитися.

ПОДІЛІТЬСЯ СВОЇМ РЕЙТИНГОМ
• Опублікуйте список з обкладинкою: власне фото, картинка однієї картки або колаж.
• Поділіться тір-листом як картинкою.

НА ТЕЛЕФОНІ ТА НА САЙТІ
Увійдіть, і списки перейдуть з вами на новий телефон і на сайт tieryourlife.com. Почате на одному пристрої продовжується на іншому. Можна почати й без акаунта: списки зберігаються на телефоні, а коли ви ввійдете через Google, то самі вирішите, чи перенести їх в акаунт. Для публікації, вподобайок і картинок за посиланням потрібно ввійти.

Світла й темна теми. 11 мов: українська, англійська, арабська, іспанська, німецька, польська, португальська (Бразилія), російська, турецька, французька та японська.

Тір-лист для всього, що вам небайдуже: улюблені фільми, ігри, аніме, альбоми, страви й місця.

Автори фото: tieryourlife.com/store-credits

This product uses the TMDB API but is not endorsed or certified by TMDB.
```

### ru · Russian

Title (29/30)

```
TierYourLife: создай тир-лист
```

Short description (64/80)

```
Тир-лист аниме, игр, фильмов и чего угодно: от S до D, с дуэлями
```

Full description (2753/4000)

```
TierYourLife — это конструктор тир-листов (tier list) для аниме, игр, фильмов, музыки и еды, без рекламы. Раскладывайте что угодно: перетаскивайте карточки по уровням от S до D, решайте сложные пары в быстрых дуэлях и смотрите, как тот же список разложили другие.

ТИР-ЛИСТ ЗА МИНУТУ
• Создайте доску и перетащите карточки в S, A, B, C и D.
• Добавляйте или убирайте уровни, если пять рядов вам не подходят.
• Хотите топ-10? Включите «Список по местам»: один столбец сверху вниз, без уровней.
• Введите название и выберите картинку для карточки: фильмы, сериалы, аниме, игры, книги, люди, растения и животные.
• Или возьмите свою картинку: загрузите фото с телефона или вставьте ссылку.

НЕ МОЖЕТЕ ВЫБРАТЬ? УСТРОЙТЕ ДУЭЛЬ
Любой список становится игрой «это или то». Встречаются две карточки, вы касаетесь той, что нравится больше, и уровни заполняются сами.
• «Умный выбор» спрашивает только о карточках, которые ещё могут сменить уровень, поэтому дуэлей нужно намного меньше.
• «Царь горы»: победитель остаётся и встречает следующую карточку.
• «Турнирная сетка»: пары играют, пока не останется одна карточка.
• «Никто не выбывает»: карточки играют круг за кругом даже после поражения, это самый ровный способ заполнить уровни.
Игру можно бросить на середине и продолжить позже.

СМОТРИТЕ, КАК РАЗЛОЖИЛИ ДРУГИЕ
Откройте чужой тир-лист и разложите те же карточки по-своему. В «Рейтингах» собраны версии списка, которыми поделились: переключайтесь между рядами автора, своими и чужими и ставьте лайки тем, с которыми согласны.

ТИР-ЛИСТЫ ПО ТЕМАМ
Листайте сообщество по разделам: аниме, фильмы и сериалы, игры, музыка, книги, еда, спорт, люди и другие. В каждом разделе есть темы, так что вы быстро найдёте спор, ради которого пришли. Следите за разделом, темой или человеком, и их новые списки появятся у вас первыми. То, что не хотите видеть, можно скрыть или пожаловаться.

ПОДЕЛИТЕСЬ СВОИМ РЕЙТИНГОМ
• Опубликуйте список с обложкой: своё фото, картинка одной карточки или коллаж.
• Поделитесь тир-листом как картинкой.

НА ТЕЛЕФОНЕ И НА САЙТЕ
Войдите, и списки перейдут с вами на новый телефон и на сайт tieryourlife.com. Начатое на одном устройстве продолжается на другом. Можно начать и без аккаунта: списки хранятся на телефоне, а когда вы войдёте через Google, то сами решите, переносить ли их в аккаунт. Для публикации, лайков и картинок по ссылке нужно войти.

Светлая и тёмная темы. 11 языков: русский, английский, арабский, испанский, немецкий, польский, португальский (Бразилия), турецкий, украинский, французский и японский.

Тир-лист для всего, что вам небезразлично: любимые фильмы, игры, аниме, альбомы, блюда и места.

Авторы фото: tieryourlife.com/store-credits

This product uses the TMDB API but is not endorsed or certified by TMDB.
```

### ar · Arabic

Title (22/30)

```
TierYourLife: تير ليست
```

Short description (79/80)

```
رتّب شخصيات الأنمي والألعاب من S إلى D، واحسم الاختيارات الصعبة بمواجهة ثنائية.
```

Full description (1366/4000)

```
اصنع تير ليست لألعابك المفضلة أو لشخصيات الأنمي. اسحب البطاقات إلى المستويات من S إلى D، أو اختر بطاقتك المفضلة في كل مواجهة. يمكنك إضافة مستويات أو حذفها وعرض أفضل عشرة اختيارات في عمود واحد. التطبيق بلا إعلانات.

اكتب اسم فيلم أو مسلسل أو لعبة أو كتاب أو شخص أو كائن حي واختر صورة للبطاقة. يمكنك أيضًا استخدام صورة من هاتفك أو لصق رابط صورة.

عندما تحتار بين بطاقتين، جرّب إحدى الألعاب الأربع. في «اختيار ذكي» تقارن البطاقات التي قد يتغير مستواها. في «ملك التل» يواجه الفائز البطاقة التالية. في «خروج المغلوب» يتقدم الفائزون حتى تبقى بطاقة واحدة. وفي «لا أحد يخرج» تستمر البطاقات في اللعب عبر جولات متتالية. يمكنك التوقف ثم المتابعة لاحقًا وتطبيق النتيجة على قائمتك.

افتح قائمة شخص آخر ورتّب البطاقات نفسها بطريقتك. تنقّل بين الترتيبات التي شاركها أصحابها وسجّل إعجابك بما يعجبك. تصفّح موضوعات مثل الألعاب والكتب والطعام والرياضة، وتابع قسمًا أو موضوعًا أو شخصًا. ويمكنك إخفاء المحتوى أو الإبلاغ عنه.

انشر قائمتك بغلاف من صورك أو بصورة بطاقة أو بمجموعة صور، وشارك ترتيبك كصورة. ابدأ من دون حساب لتُحفظ قوائمك على هاتفك. عند تسجيل الدخول بحساب Google، يمكنك نقل قوائمك إلى حسابك ومتابعة تعديلها من هاتف آخر أو عبر tieryourlife.com. يدعم التطبيق المظهرين الفاتح والداكن و١١ لغة.

يتطلب نشر القوائم وتسجيل الإعجاب وإضافة صورة من رابط تسجيل الدخول.

حقوق الصور: tieryourlife.com/store-credits

This product uses the TMDB API but is not endorsed or certified by TMDB.
```

### de · German

Title (29/30)

```
TierYourLife: Tier List Maker
```

Short description (74/80)

```
Erstelle deine Rangliste für Spiele und Anime. Im Zweifel hilft ein Duell.
```

Full description (1852/4000)

```
Welcher Film gehört in die S-Stufe? Erstelle deine eigene Tierliste für Filme, Spiele oder Anime-Figuren. Ziehe die Karten in die Stufen S bis D oder entscheide im direkten Duell. Für deine Top 10 kannst du die Karten in einer Spalte anordnen. Die App ist werbefrei.

Gib den Namen eines Films, einer Serie, eines Spiels, eines Buches, einer Person, einer Pflanze oder eines Tiers ein und wähle ein Bild aus. Du kannst auch ein Foto vom Handy oder einen Bildlink verwenden.

Fällt dir die Wahl schwer, lass zwei Karten gegeneinander antreten. „Clevere Auswahl“ vergleicht Karten, deren Stufe sich noch ändern kann. Bei „König des Hügels“ trifft der Sieger auf die nächste Karte. Im „Turnierbaum“ kommen die Sieger weiter, bis eine Karte übrig bleibt. Bei „Keiner fliegt raus“ bleiben die Karten über mehrere Runden im Spiel. Pausiere jederzeit, spiele später weiter und übernimm das Ergebnis in deine Liste.

Öffne die Liste einer anderen Person und ordne dieselben Karten selbst ein. Wechsle zwischen den geteilten Ranglisten und gib deinen Favoriten ein Like. Entdecke Listen zu Spielen, Musik, Essen oder Sport. Folge Themen, Bereichen und Personen. Inhalte kannst du ausblenden oder melden.

Veröffentliche eine Liste mit einem eigenen Foto, einem Kartenbild oder einer Collage als Titelbild. Deine Rangliste kannst du auch als Bild teilen. Ohne Konto bleiben deine Listen auf dem Handy. Wenn du dich mit Google anmeldest, kannst du deine Listen in dein Konto übernehmen und sie auf einem anderen Handy oder auf tieryourlife.com weiterbearbeiten. Die App bietet ein helles und ein dunkles Design sowie elf Sprachen.

Zum Veröffentlichen, für Likes und zum Hinzufügen von Bildern über einen Link ist eine Anmeldung erforderlich.

Bildnachweise: tieryourlife.com/store-credits

This product uses the TMDB API but is not endorsed or certified by TMDB.
```

### es · Spanish

Title (29/30)

```
TierYourLife: crea tier lists
```

Short description (79/80)

```
Crea un ranking de juegos y personajes de anime. Si dudas, decide con un duelo.
```

Full description (1776/4000)

```
¿Qué personaje de anime merece el nivel S? Crea una tier list con tus favoritos, arrastra las tarjetas de S a D y compara tu lista de niveles con las que han compartido otras personas. También puedes ordenar tu top 10 en una sola columna. La aplicación no tiene anuncios.

Busca una película, una serie, un juego, un libro, una persona, una planta o un animal por su nombre y elige una imagen para la tarjeta. También puedes usar una foto del móvil o pegar un enlace a una imagen.

Si no sabes cuál poner primero, compara dos tarjetas. «Elección inteligente» te propone las que todavía podrían cambiar de nivel. En «Rey de la colina», la ganadora se enfrenta a la siguiente. En «Eliminatoria» avanzan las ganadoras hasta que solo queda una. Con «Nadie queda fuera», las tarjetas siguen en juego durante varias rondas. Puedes hacer una pausa, continuar más tarde y aplicar el resultado a tu lista.

Abre la lista de otra persona y ordena las mismas tarjetas a tu manera. Alterna entre las clasificaciones compartidas y marca con un me gusta las que prefieras. Explora temas de anime, música, comida o deportes. Sigue secciones, temas o personas, y oculta o denuncia contenido si lo necesitas.

Publica tu lista con una foto propia, una imagen de tarjeta o un collage como portada. También puedes compartir tu clasificación como imagen. Empieza sin cuenta para guardar las listas en tu móvil. Al iniciar sesión con Google, puedes pasarlas a tu cuenta y seguir editándolas en otro teléfono o en tieryourlife.com. Disponible en once idiomas, con temas claro y oscuro.

Para publicar, dar me gusta o añadir una imagen mediante un enlace, inicia sesión.

Créditos de las fotos: tieryourlife.com/store-credits

This product uses the TMDB API but is not endorsed or certified by TMDB.
```

### fr · French

Title (27/30)

```
TierYourLife : ma tier list
```

Short description (78/80)

```
Classez jeux, films et personnages d’anime de S à D. Un doute ? Place au duel.
```

Full description (1902/4000)

```
Quel personnage mérite le rang S ? Créez votre tier list de personnages d’anime, de jeux ou de films. Glissez les cartes dans les rangs de S à D ou départagez deux favoris en duel. Pour un top 10, vous pouvez afficher votre classement sur une seule colonne. L’application est sans publicité.

Cherchez un film, une série, un jeu, un livre, une personne, une plante ou un animal par son nom, puis choisissez une image. Vous pouvez aussi utiliser une photo de votre téléphone ou coller un lien vers une image.

Difficile de trancher ? Comparez les cartes deux par deux. « Choix malin » vous propose celles qui peuvent encore changer de rang. Dans « Roi de la colline », la gagnante affronte la carte suivante. En « Élimination directe », les gagnantes avancent jusqu’à la finale. Avec « Personne n’est éliminé », les cartes restent en jeu au fil des manches. Vous pouvez interrompre la partie, la reprendre plus tard et appliquer le résultat à votre liste.

Ouvrez une liste de la communauté et classez les mêmes cartes à votre façon. Passez d’un classement partagé à l’autre et indiquez ceux que vous aimez. Parcourez les listes par thème, des animés aux sports en passant par la cuisine. Suivez des rubriques, des thèmes ou des personnes. Vous pouvez masquer ou signaler un contenu.

Publiez votre liste avec une photo, l’image d’une carte ou un collage en couverture. Partagez aussi votre classement sous forme d’image. Commencez sans compte pour garder vos listes sur votre téléphone. En vous connectant avec Google, vous pouvez transférer vos listes vers votre compte et les reprendre sur un autre téléphone ou sur tieryourlife.com. Onze langues, avec un thème clair et un thème sombre.

Connectez-vous pour publier, aimer un classement ou ajouter une image à partir d’un lien.

Crédits photo : tieryourlife.com/store-credits

This product uses the TMDB API but is not endorsed or certified by TMDB.
```

### ja · Japanese

Title (21/30)

```
TierYourLife ティア表メーカー
```

Short description (31/80)

```
ゲームやアニメのキャラでランキング作成。迷ったら2枚ずつ対決。
```

Full description (844/4000)

```
好きなアニメのキャラやゲームを並べて、自分だけのティア表を作ろう。カードをS〜Dの段にドラッグしたり、2枚ずつ比べて順位を決めたりできます。段の追加や削除もでき、ベスト10は1列のランキングで表示できます。広告はありません。

映画やドラマ、ゲーム、本、人物、動植物の名前で検索して、カードの画像を選びます。スマートフォンの写真や、画像へのリンクも使えます。

順位に迷ったら、2枚のうち好きな方を選んでみましょう。「スマート」は、まだランクが変わりそうなカードを優先します。「勝ち抜き戦」では勝ったカードが次のカードと対決。「トーナメント」では最後の1枚まで勝者が進みます。「負けても残る」では負けたカードも次のラウンドに参加します。途中で休んであとから再開したり、結果を自分の表に反映したりできます。

ほかの人のリストを開いて、同じカードを自分の好みで並べてみましょう。公開されたランキングを切り替えて見比べ、気に入ったものに「いいね」を付けられます。アニメ、音楽、食べ物、スポーツなどのリストを探したり、カテゴリやトピック、投稿者をフォローしたりできます。コンテンツの非表示や報告もできます。

自分の写真、カードの画像、コラージュから表紙を選んでリストを公開できます。完成したティア表は画像として共有できます。アカウントなしで始めるとリストは端末に保存されます。Googleでログインすると、端末のリストをアカウントに移して、別のスマートフォンやtieryourlife.comで続きを編集できます。ライト・ダークテーマと日本語を含む11言語に対応しています。

リストの公開、ランキングへの「いいね」、リンクからの画像追加にはログインが必要です。

写真のクレジット：tieryourlife.com/store-credits

This product uses the TMDB API but is not endorsed or certified by TMDB.
```

### pl · Polish

Title (29/30)

```
TierYourLife: moja tier lista
```

Short description (75/80)

```
Ułóż ranking gier i postaci z anime. Trudny wybór rozstrzygnij w pojedynku.
```

Full description (1680/4000)

```
Która postać z anime zasługuje na poziom S? Ułóż własną tier listę gier, filmów lub postaci. Przeciągaj karty na poziomy od S do D albo porównuj je w pojedynkach. Możesz zmienić liczbę poziomów lub ustawić swoje top 10 w jednej kolumnie. Aplikacja nie wyświetla reklam.

Wpisz nazwę filmu, serialu, gry, książki, rośliny lub zwierzęcia albo nazwisko osoby i wybierz ilustrację do karty. Możesz też użyć zdjęcia z telefonu lub wkleić link do obrazu.

Gdy trudno ustalić kolejność, porównuj karty parami. „Sprytny wybór” podsuwa karty, które mogą jeszcze zmienić poziom. W trybie „Król wzgórza” zwycięska karta mierzy się z następną. W trybie „Drabinka” zwycięzcy awansują aż do finału. W trybie „Nikt nie odpada” karty pozostają w grze przez kolejne rundy. Przerwij grę w dowolnym momencie, wróć do niej później i zastosuj wynik na swojej liście.

Otwórz cudzą listę i ułóż te same karty po swojemu. Przełączaj się między udostępnionymi rankingami i polub te, z którymi się zgadzasz. Przeglądaj listy o anime, muzyce, jedzeniu czy sporcie. Obserwuj działy, tematy i autorów. Możesz też ukrywać lub zgłaszać treści.

Opublikuj listę z własnym zdjęciem, obrazem z karty lub kolażem na okładce. Gotowy ranking możesz udostępnić jako obraz. Zacznij bez konta, a listy zapiszą się na telefonie. Po zalogowaniu przez Google możesz przenieść listy na swoje konto i dalej je edytować na innym telefonie lub w serwisie tieryourlife.com. Do wyboru masz jasny i ciemny motyw oraz 11 języków.

Publikowanie, polubienia i dodawanie obrazów z linku wymagają zalogowania się.

Autorzy zdjęć: tieryourlife.com/store-credits

This product uses the TMDB API but is not endorsed or certified by TMDB.
```

### pt-BR · Portuguese (Brazil)

Title (29/30)

```
TierYourLife: crie tier lists
```

Short description (79/80)

```
Crie um ranking de personagens de anime e jogos. Na dúvida, decida em um duelo.
```

Full description (1688/4000)

```
Qual personagem merece o nível S? Monte sua tier list de animes, jogos ou filmes e arraste os cartões para os níveis de S a D. Compare seu ranking com os de outras pessoas ou organize seu top 10 em uma única coluna. O app não tem anúncios.

Busque pelo nome de um filme, série, jogo, livro, pessoa, planta ou animal e escolha uma imagem para o cartão. Você também pode usar uma foto do celular ou colar o link de uma imagem.

Na dúvida, compare dois cartões por vez. A “Escolha inteligente” prioriza os que ainda podem mudar de nível. No “Rei da colina”, o vencedor enfrenta o próximo cartão. No “Mata-mata”, os vencedores avançam até a final. Em “Ninguém sai”, os cartões continuam na disputa ao longo das rodadas. Você pode parar, retomar o jogo mais tarde e aplicar o resultado à sua lista.

Abra a lista de outra pessoa e coloque os mesmos cartões na sua ordem. Alterne entre as classificações compartilhadas e curta as suas favoritas. Explore listas de animes, música, comida ou esportes. Siga seções, assuntos ou pessoas para acompanhar novas listas. Você também pode ocultar ou denunciar conteúdo.

Publique sua lista com uma foto, a imagem de um cartão ou uma colagem na capa. Compartilhe a classificação como imagem. Comece sem conta e suas listas ficam no celular. Ao entrar com o Google, você pode transferir suas listas para a conta e continuar a editá-las em outro celular ou no site tieryourlife.com. O app tem temas claro e escuro e está disponível em 11 idiomas.

Para publicar, curtir classificações ou adicionar uma imagem por link, faça login.

Créditos das fotos: tieryourlife.com/store-credits

This product uses the TMDB API but is not endorsed or certified by TMDB.
```

### tr · Turkish

Title (23/30)

```
TierYourLife: Tier List
```

Short description (80/80)

```
Sıralama listeni oluştur. Oyunları ve anime karakterlerini düelloda karşılaştır.
```

Full description (1743/4000)

```
Hangi anime karakteri S seviyesini hak ediyor? Oyunlar, filmler veya karakterler için kendi sıralama listeni oluştur. Kartları S’den D’ye seviyelere sürükle ya da iki kartı düelloda karşılaştır. İlk onunu tek sütunda da gösterebilirsin. Uygulamada reklam yok.

Bir film, dizi, oyun, kitap, kişi, bitki ya da hayvan adını arat ve kartın için bir görsel seç. Telefonundan fotoğraf ekleyebilir veya bir görselin bağlantısını yapıştırabilirsin.

Karar vermek zor geliyorsa iki kartı karşılaştır. “Akıllı seçim” seviyesi hâlâ değişebilecek kartlara öncelik verir. “Tepenin kralı” modunda kazanan, sıradaki kartla karşılaşır. “Eleme” modunda kazananlar finale kadar ilerler. “Kimse elenmez” modunda kartlar sonraki turlarda da yarışır. Oyuna ara verebilir, sonra kaldığın yerden devam edip sonucu listene uygulayabilirsin.

Başkasının listesini aç ve aynı kartları kendi zevkine göre sırala. Paylaşılan sıralamalar arasında geçiş yap ve katıldığın sıralamaları beğen. Anime, müzik, yemek veya spor listelerine göz at. Yeni listelerden haberdar olmak için bölümleri, konuları ya da kişileri takip et. İçerikleri gizleyebilir veya bildirebilirsin.

Kendi fotoğrafını, bir kart görselini ya da kolajı kapak yapıp listeni yayımla. Sıralamanı görsel olarak da paylaşabilirsin. Hesap açmadan başlarsan listelerin telefonunda saklanır. Google ile giriş yaptığında listelerini hesabına aktarabilir, başka bir telefonda veya tieryourlife.com’da düzenlemeye devam edebilirsin. Açık ve koyu tema ile Türkçe dâhil 11 dil seçeneği var.

Liste yayımlamak, sıralamaları beğenmek veya bağlantıyla görsel eklemek için giriş yapman gerekir.

Fotoğraf kaynakları: tieryourlife.com/store-credits

This product uses the TMDB API but is not endorsed or certified by TMDB.
```

## Checked against the app

**Game names** are the picker's own titles, `feature/play/presentation/src/main/res/values*/strings.xml`, shown by `PickerSheet.kt` (`GameKind` → `play_game_*`). Each locale's full description contains all four exactly (checked by script):

| Locale | `play_game_smart` | `play_game_hill` | `play_game_bracket` | `play_game_swiss` |
|---|---|---|---|---|
| en-US | Smart | King of the hill | Bracket | Losers stay |
| uk | Розумний вибір | Цар гори | Турнірна сітка | Ніхто не вибуває |
| ru | Умный выбор | Царь горы | Турнирная сетка | Никто не выбывает |
| ar | اختيار ذكي | ملك التل | خروج المغلوب | لا أحد يخرج |
| de | Clevere Auswahl | König des Hügels | Turnierbaum | Keiner fliegt raus |
| es | Elección inteligente | Rey de la colina | Eliminatoria | Nadie queda fuera |
| fr | Choix malin | Roi de la colline | Élimination directe | Personne n’est éliminé |
| ja | スマート | 勝ち抜き戦 | トーナメント | 負けても残る |
| pl | Sprytny wybór | Król wzgórza | Drabinka | Nikt nie odpada |
| pt-BR | Escolha inteligente | Rei da colina | Mata-mata | Ninguém sai |
| tr | Akıllı seçim | Tepenin kralı | Eleme | Kimse elenmez |

**Claims** (resource names; default `values` unless said):

- *Guest lists stay on the phone, moved into the account by choice on Google sign-in:* `feature/account/presentation`: `merge_title`, `merge_body` («…made without an account. Move into …?»), `merge_action_move_in`, `merge_action_keep_here`, `merge_footnote`; Google is the only sign-in (`account_action_sign_in_google`).
- *Rankings show shared versions; showing yours and liking need sign-in:* `core/theme`: `ranking_offer_show`, `ranking_offer_sign_in`, `ranking_choice_storage_guest`; `feature/community/presentation`: `community_rankings_title` (uk/ru «Рейтинги»), `community_rankings_body`, `community_sign_in_to_show_ranking`, `community_sign_in_to_like`, `community_remove_from_rankings`.
- *Losers stay is not a knockout:* `swissRound` in `feature/play/domain/.../Games.kt` pairs every card each round and drops none; a card left without a partner sits that round out. The knockout is Bracket (`play_game_bracket_short`).
- *What needs sign-in:* publishing (`publish_sheet_needs_account`, `list_settings_public_needs_account`, which also says reading and saving others' lists needs none), likes (`community_sign_in_to_like`), pictures from links (`item_search_link_sign_in_text`), showing a ranking (`play_sign_in_to_show`).
- *Editor:* ranked list `tier_list_settings_mode_ranked` (uk «Список за місцями», ru «Список по местам»), `tier_editor_add_title`, `tier_editor_remove`; picture search kinds `item_search_kind_*` (film, series, person, anime, manga, character, game, artist, album, book, animal, plant); `item_search_link_paste`, `item_search_link_upload`; leaving a game `play_game_kept`.
- *Cover and sharing:* `cover_picker_gallery`, `cover_picker_tab_cards`, `cover_picker_status_automatic` (collage); `share_whole_list`, `share_short` (the picture in the Share window; no publishing needed).
- *Community:* `following_empty_body` (follow a section, a topic or a person), `community_action_hide`, `community_action_report`; section names `category_*` in `feature/tier/board`.
- *11 languages:* `app/src/main/res/xml/locales_config.xml`. *Themes:* `feature/settings`: `theme_light`, `theme_dark`, `theme_system`.
- *No ads:* no advertising library in `gradle/libs.versions.toml`. *TMDB line:* `tmdb_attribution` in `core/theme`.

The en-US example topics are server data: «Fruit», «Desserts» and «Cheese» were read from the live Food section (production proxy, 04.12.2026); «Soup» and «Picnic» were not among its first topics and were replaced.

The app's own `play_game_swiss_short` now reads «Round after round · fine tiers» in all 11 languages, the same as the site.

## Screenshots

**What Play shows now (v6, since 20.11) is English only.** The six frames in `_coordination/closed-test-2026-11/listing-art-v5/out/v6/` are real-app captures in English (frame 1 «Dog breeds» with a card lifted, frame 2 a Smart duel on ice cream) with English headlines added by `compose6.cjs` from `scenes6.json`. With no localized frames Play shows this set on every language's page.

**`StoreListingScreenshotTest` is English only as well.** It sets no locale, and the boards, card names, tier captions, list titles and topic names are English strings in the test. The app's own labels would follow the emulator's language, so on a non-English emulator the first two pictures (`hero-board`, `drag`) come out half translated. `openRankings()` and `pageUnderSheet()` find nodes by the English «More options» and «Rankings ·», so in another language the run stops at the fourth picture. Its pictures are also not the ones in Play: Danylo turned that drawn-fruit set (v4) down on 20.11.

**For each locale's first two frames to match its language:**

1. Reshoot the two screens with the app in that language (per-app language in Settings): the board and the duel, on lists whose titles and card names exist in that language.
2. Write the two headlines and the frame-1 subline per language. uk and ru are in `listing-2026-11-28.md`; the eight others are still to write (a Designer task).
3. Give `compose6.cjs` a scenes file per locale (it already takes the file as its argument) and an output folder per locale (it always writes to `out/v6`). Its headline font, Nunito, has no Arabic or Japanese, and the headline sits on the left; ar and ja need a font, and ar a right-aligned layout.
4. Check frames 1–2 at the size Play shows them in search results, where the headline must still read.
5. Upload them under each translation in Play Console (Danylo's or the coordinator's step).
