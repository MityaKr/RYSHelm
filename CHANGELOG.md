# RYSHelm: история версий

## 0.2.29 (25.12.2026)

- Приглашение в команду и другие уведомления больше не закрывают вкладки окна «Сервер»: они встают внизу слева.
- EN: Team invites and other notices no longer cover the tabs of the Server window: they show at the bottom left.

## 0.2.28 (25.12.2026)

- Новый бан или заглушение перенесённого игрока действует и под его прежними UUID: зайти или писать со старого больше не выйдет. Неважно, какой из ников назвать в команде.
- Снятие бана и заглушения снимает их со всех UUID игрока. В окне и карточке наказание видно под любым из них.
- EN: A new ban or mute of a moved player holds under their former UUIDs too: the old one can no longer join or write. Either name works in the command.
- EN: Lifting a ban or a mute lifts it for all UUIDs of the player. The window and the player card show it under any of them.

## 0.2.27 (25.12.2026)

- Бан перенесённого игрока снимается и по его прежнему нику. Раньше команда писала «бан снят», а под новым UUID он оставался.
- EN: The ban of a moved player can be lifted by the old name too. Before, the command said the ban was lifted while the new UUID stayed banned.

## 0.2.26 (25.12.2026)

- Перенос игрока: бан из списка игры теперь переносит само ядро (нужен RYSCore 1.34.2), поэтому сбой в данных «Сервера» его не снимет. Снятие бана по-прежнему снимает оба, даже если об игроке ничего не было записано.
- EN: Moving a player: the game ban is now carried by the core itself (needs RYSCore 1.34.2), so a failure in RYSHelm data never lifts it. Lifting a ban still lifts both, even if nothing was recorded about the player.

## 0.2.25 (25.12.2026)

- Перенос игрока на новый UUID (`/rys player move`, нужен RYSCore 1.34.1): переезжают роль модератора, наказания с историей, заметки, жалобы, принятые правила, наигранное время, паузы наборов и заморозка. Если под новым UUID уже что-то записано, всё складывается.
- Бан перенос не снимает: он действует и под старым, и под новым UUID, срок тот же. Снятие бана снимает оба.
- В журнале персонала видно, кто перенёс игрока, с какого UUID и что переехало. Прежние строки журнала не меняются.
- EN: Moving a player to a new UUID (`/rys player move`, needs RYSCore 1.34.1) carries the moderator role, punishments with their history, notes, reports, accepted rules, play time, kit cooldowns and freezing. If the new UUID already has records, both are kept together.
- EN: Moving never lifts a ban: it holds under both the old and the new UUID with the same term. Lifting the ban lifts both.
- EN: The staff journal shows who moved the player, from which UUID and what was carried. Older journal lines do not change.

## 0.2.24 (25.12.2026)

- Модератор снова может укоротить свой бан, если прямо перед ним оператор снял прежний. Мод отличает снятое наказание от заменённого по номеру, а не по времени.
- EN: A moderator can shorten their own ban again when an operator lifted the previous one right before it. A lifted punishment and a replaced one are now told apart by id, not by time.

## 0.2.23 (25.12.2026)

- Длина всего, что приходит из окна, проверяется на сервере: слишком длинная причина наказания обрезается до 300 знаков и не ломает журнал.
- Игрок, которого сняли с роли модератора, больше не может снимать наказания, выданные им раньше. Командами и окном теперь одинаково.
- Пока правила сервера не приняты, из команд `/rys` работают только `/rys rules` и выход. Раньше так можно было телепортироваться домой или взять набор. Кнопки набора и сундука Края тоже ждут.
- EN: The server checks the length of everything that comes from the window: a punishment reason is cut to 300 characters and can't break the journal.
- EN: A player who is no longer a moderator can't lift the punishments they gave before. The commands and the window now agree.
- EN: Until the server rules are accepted, only `/rys rules` and leaving work among the `/rys` commands. Before, you could teleport home or take a kit that way. The kit and ender chest buttons wait too.

## 0.2.22 (24.12.2026)

- Потолки модератора читаются правильно: «макс. 1 день» вместо «до 1 день». То же в окне наказания, в отказе и в журнале.
- Вкладка «Роли»: над таблицей прав больше нет лишнего пустого списка со стрелкой.
- EN: The Russian wording of the moderator's limits is fixed in the roles table, the punishment window, the refusal and the journal.
- EN: The Roles tab no longer has a stray empty list with an arrow above the table of rights.

## 0.2.21 (24.12.2026)

- Пункты правил видны сразу: в форме жалобы, в окне наказания и в списке жалоб. Раньше они появлялись, только если сначала открыть вкладку «Правила».
- EN: Rule items are there right away: in the complaint form, in the punishment window and in the list of complaints. Before, they showed up only after opening the Rules tab first.

## 0.2.20 (24.12.2026)

- `/report` ищет игрока среди тех, кто в сети или уже заходил, и больше не задерживает сервер на незнакомом нике.
- Модератор не может заменить чужое наказание более коротким и снять бан, данный командой игры. Продлить чужое и поменять своё можно, как раньше, но снять продлённое чужое может только оператор.
- Чужой инвентарь: Shift кладёт вещи только в рюкзак и панель. Нет места, вещь остаётся у тебя. Свой инвентарь через это окно не открывается.
- «Заморозить» и «Позвать» не действуют на равных и старших по роли, разморозить себя нельзя.
- После остановки сервера «где видели», «был в сети» и «наиграно» верны и у тех, кто был в игре.
- В шапке окна «Сервер» больше нет шестерёнки, которая открывала не настройки. «Клавиши и колесо» теперь первой строкой во вкладке «Настройки», а у всех игроков, как и раньше, на панели кнопок в инвентаре и в колесе.
- Жалоба: у выбора пункта правил одна кнопка во всю ширину и одна стрелка.
- Журнал: значок больше не закрывает подсказку в поле «Игрок или модератор».
- EN: `/report` looks for the player among those online or seen before, and an unknown name no longer makes the server wait.
- EN: A moderator can't replace someone else's punishment with a shorter one or lift a ban given by the game's command. Extending it and changing your own still works, but only an operator can lift someone else's punishment you extended.
- EN: Another player's inventory: Shift puts items only into the backpack and hotbar. With no room the item stays with you. Your own inventory does not open in this window.
- EN: "Freeze" and "Summon" don't work on staff of the same or a higher role, and you can't unfreeze yourself.
- EN: After a server stop "last seen", the last place and the play time are right for those who were online too.
- EN: The "Server" window no longer has a gear in its header that opened something other than settings. "Keys and wheel" is now the first line of the "Settings" tab, and everyone still has it on the button panel in the inventory and in the wheel.
- EN: Reports: picking a rule is one full-width button with one arrow.
- EN: Journal: the icon no longer covers the hint in the "Player or moderator" field.

## 0.2.19 (24.12.2026)

- Тексты на «ты», как во всей семье. На «вы» говорят только окно правил при входе и экран бана.
- «Заглушить» везде стало «Мут»: «Мут», «Снять мут», «мут 1 ч», «Ты в муте». Команды, права и файлы прежние.
- Окно наказания короче: вместо врезки одна строка «1 предупреждение за 3 дня · по правилам: мут 1 ч». Что закрывает мут и кто его снимет, говорит значок «i» у слова «Срок».
- Жалоба: «Не подтвердилось» и «Закрыть: наказан» стали кнопками. Что узнает автор жалобы, говорит значок «i» рядом с ними.
- Нужно ядро RYSCore 1.31.1.
- EN: The punish window is shorter: one line "1 warning in 3 days · by the rules: mute 1 h" instead of a filled box, and what a mute blocks is under the "i" next to "Duration". In a report "Not confirmed" and "Close: punished" are real buttons, and what the reporter learns is under the "i" next to them. Requires RYSCore 1.31.1.

## 0.2.18 (24.12.2026)

- Имена как в игре: Эндер-сундук, Незер, Энд. «Лестница» в настройках стала «Лестницей наказаний».
- Кнопки карточки игрока делят ряд по длине слов: «Предупредить» и «Эндер-сундук» больше не обрезаются.
- Жалоба: измерение стоит в заголовке «Где это было», головы игроков на карте его больше не закрывают.
- EN: "Ladder" in the settings is now "Punishment ladder". Buttons of the player card share a row by the length of their words, so none is cut. In a report the dimension stands in the "Where it happened" header instead of under the players' heads on the map.

## 0.2.17 (24.12.2026)

- Окно правил закрывается клавишей инвентаря (E), как и клавишей Esc: правила при этом не приняты, напоминание остаётся. В окне «Сервер» E сначала закрывает раскрытый список, окно наказания или меню игрока, а потом само окно. Нужно ядро RYSCore 1.29.0.
- EN: The inventory key (E) now closes the rules window, just like Esc: the rules stay unaccepted and the reminder remains. In the Server window E first closes an open list, the punish window or a player's menu, then the window. Requires RYSCore 1.29.0.

## 0.2.16 (02.12.2026)

- Ядро RYSCore больше не вложено в jar мода: теперь это отдельный обязательный мод-библиотека. Положите jar RYSCore (1.18.0 или новее) в `mods` рядом с модом; без него NeoForge при запуске сообщит, что не хватает RYSCore. Больше ничего не менялось.
- EN: The core library is now a separate required mod: RYSCore is no longer bundled in this jar. Put RYSCore (1.18.0 or newer) into `mods` next to this mod; without it NeoForge stops at launch and names the missing mod. Nothing else changed.

## 0.2.15 (24.11.2026)

- Окно наказания: у списка «Пункт правил» одна рамка и одна стрелка. Раньше поверх кнопки списка рисовалась вторая рамка на всю ширину со второй стрелкой.
- Подсказка поиска в шапке окна «Сервер» короче («Игрок, жалоба, журнал») и больше не заходит под плашку клавиши «/» в теме Slate. Подсказка любого поля окна, которая не помещается, обрезается многоточием; у поиска полная видна при наведении.
- EN: Punish window: the "Rule" dropdown has one frame and one arrow; a second full-width frame with a second arrow was drawn over it. The search hint in the Server window header is shorter ("Player, report, journal") and no longer runs under the "/" key plate in the Slate theme; any field hint that does not fit ends with an ellipsis.

## 0.2.14 (24.11.2026)

- Ядро RYSCore 1.18.0: в теме Vanilla Refined подсказки светлые, в цвет окна, вместо почти чёрных с фиолетовой рамкой; у переключателей с вариантами («Тема», «Размер интерфейса») выбранный вариант стоит с равным отступом со всех сторон на любом масштабе.
- EN: RYSCore 1.18.0: tooltips in the Vanilla Refined theme are light, in the window's colours, instead of near-black with a purple border; the selected option of a segmented switch ("Theme", "Interface size") sits with an equal inset on all sides at any scale.

## 0.2.13 (24.11.2026)

- Роль игрока на клиенте обновляется сразу после ванильных `/op` и `/deop`: колесо и окно «Сервер» показывают кольцо «Оператор» и вкладки персонала по новой роли. Раньше роль приходила только при входе, и снятый оператор до перезахода видел их (сервер его действия всё равно отклонял). Найдено проверкой 24.11 на тестовой копии.
- Ядро RYSCore 1.17.3 (поля ввода в теме vanilla в кегле макета).
- EN: The client learns a new role right after vanilla `/op` and `/deop`: the wheel and the Server window show the Operator ring and the staff tabs by the new role. Before, the role came only on login, so a de-opped player saw them until relogging (the server still rejected the actions). RYSCore 1.17.3.

## 0.2.12 (24.11.2026)

- `/rys admin journal` пишет действие словами, как окно «Сервер»: «Dev собрал набор check1123» вместо «Dev kit_create check1123». Окно и команда строят строку журнала одним кодом, на языке читателя, старые записи тоже.
- Глаголы журнала есть у всех видов записей, включая запасные «Места»; вид без перевода (запись будущей версии) показывается словами без подчёркиваний. Тест проверяет, что каждый вид, который пишет код, переведён на оба языка.
- EN: `/rys admin journal` shows the action in words, like the Server window: "Dev created kit check1123" instead of "Dev kit_create check1123". Every journal entry type has a verb in both languages (checked by a test); an unknown type is shown as words.

## 0.2.11 (24.11.2026)

- Иконка мода (витраж «Роза») в списке модов игры; файл иконки для страницы CurseForge лежит в `docs/icon-400.png`.
- EN: Mod icon (stained-glass "Rose") shown in the in-game mod list; a 400x400 icon for the CurseForge page is in `docs/icon-400.png`.

## 0.2.10 (23.11.2026)

- Ядро RYSCore 1.17.2: цифры клавиш у секторов колеса плашками, вкладки колец «Моё | Оператор» больше не наезжают на цифру «1».
- EN: RYSCore 1.17.2: wheel sector keys drawn as key caps, ring tabs no longer overlap the "1".

## 0.2.9 (23.11.2026)

Остатки русского текста в коде убраны: к публикации на CurseForge интерфейс полностью английский.

- Правила сервера по умолчанию на двух языках. На новом сервере с русским языком системы в `config/ryshelm/rules.md` ложатся прежние русские правила, на любом другом английские. Готовый файл правил не меняется.
- Журнал персонала на языке читателя. Новая запись хранит рядом с прежней русской строкой ключи, окно «Сервер» и `/rys admin journal` собирают её на языке оператора: сроки, «только смотрел», состояние жалобы, изменения настроек. Старые записи читаются и показываются как были. «Консоль» и «сервер» в журнале и истории наказаний тоже переводятся.
- В списке банов игры у бана из консоли источник «Server».
- Отчёт шага переезда `admin` (`/rys migrate`) по ключам `ryshelm.migrate.*`, в отчёт по-английски, как лог и файл переезда ядра. Подпись перенесённого заглушения на языке системы сервера.
- Ошибка разбора лестницы в настройках показывает введённую строку на любом языке.
- Логи сервера и тексты исключений по-английски. Неиспользуемые русские подписи логики (`Term.label`, `Kind.noun`, `Ladder.Step.label`, `KitRule.label`) убраны, слова даёт `Lang`.
- Ядро 1.17.1 внутри jar: подписи мыши и клавиш и ответы `/rys migrate` на языке игры.
- Тесты: английские правила по умолчанию, журнал ключами (запись, чтение, старые записи), ключи из `Said.of` есть в файлах перевода.

### English

The last hardcoded Russian text is gone: the whole interface is ready in English.

- Default server rules come in two languages. A new server on a Russian system gets the Russian rules in `config/ryshelm/rules.md`, any other gets English ones. An existing rules file is never touched.
- The staff journal follows the reader's language. New entries keep translation keys next to the Russian line on disk, so the Server window and `/rys admin journal` show them in the operator's language. Old entries read as before.
- Bans from the console show "Server" as the source in the game's ban list.
- The `admin` migration step (`/rys migrate`) reports in English, like the core's migration log and report file.
- Server logs and exception messages are in English.
- Bundled RYSCore 1.17.1: mouse and key labels and `/rys migrate` replies follow the game language.

## 0.2.8 (23.11.2026)

Окно «Сервер» и сообщения мода на двух языках.

- Весь текст игроку идёт через файлы перевода `ru_ru.json` и `en_us.json`: вкладки, кнопки, подсказки, окно наказания, правила при входе, колесо, уведомления, ответы команд `/rys admin …`, `/report`, `/sc`, экраны бана и выгона. Русский текст прежний, английский новый. Склонения как в семье (`.one`, `.few`, `.many`).
- Сервер пишет игроку на языке, который тот выбрал в игре. Клиент без мода видит готовый текст на своём языке, а не ключ перевода (экраны отключения, чат персонала и заголовки сундуков идут `translatableWithFallback`). Консоль получает английский.
- Журнал персонала и логи сервера на диске не менялись. Окно показывает строки журнала на языке игрока; в русском «включил белый список» вместо «включён белый список».
- В файлах перевода не хватало короткого имени «Корзина» (RU) и «Return» (EN) для колеса, добавлены.
- Тест `LangFilesTest`: ключи двух файлов совпадают, у склоняемых ключей все формы, подстановки сходятся, в коде окна нет русских строк, каждый ключ из кода есть в файлах, русские сроки слово в слово прежние.

### English

The Server window and all mod messages now come in Russian and English.

- Every player-facing line goes through `ru_ru.json` and `en_us.json`: tabs, buttons, hints, the punishment dialog, rules on join, the action wheel, notices, replies to `/rys admin …`, `/report`, `/sc`, ban and kick screens.
- The server answers each player in the language they picked in the game. A client without the mod still sees readable text in its language, never a raw key. The console gets English.
- The staff journal and server logs on disk are unchanged; the window shows journal lines in the viewer's language.

## 0.2.7 (20.11.2026)

Решение автора 20.11 по вопросу 1 разбора логики 19.11: «Если это работает, можем дать возможность пользоваться». Раздел 9 проверен по коду и тестам и открыт.

- Наборы, антиспам, белый список и «отошёл» больше не считаются отложенными, умолчания для сервера друзей: наборов нет (оператор собирает `/rys admin kits create <имя> [once|0|30m|1d]`, игрок берёт `/rys kit <имя>` или из колеса), стартовый набор выключен, антиспам выключен, белый список выключен, «отошёл» через 5 минут, выход по простою выключен. Всё включается во вкладке «Настройки» окна «Сервер».
- Белый список: включение кладёт в список всех, кто сейчас в сети, и каждого пишет в журнал. Раньше от переключателя вылетали все, кроме включившего.
- Отчёт переезда `admin`: наборы FTB Essentials не переносятся, строка отчёта говорит, как собрать свои (на сервере RepYS наборов FTB нет).
- Ядро 1.17.0 внутри jar: уведомления семьи не ложатся на миникарту, выезжают сверху.

## 0.2.6 (20.11.2026)

- Ядро 1.16.0 внутри jar: колесо действий с подменю сбоку и подписями в середине.
- Короткие имена действий для тесного сектора колеса: «Сундук», «Чат», «Возврат», «Бог», «Инвентарь», «Правила»; в EN «Ender», «Staff», «Trash», «God», «Inventory», «Rules».

## 0.2.5 (19.11.2026)

- Ядро 1.15.5 внутри jar, в jar лежат LICENSE и NOTICE (код под MPL-2.0). Поведение мода не менялось.

## 0.2.4 (черновик, 19.11.2026)

Отзыв автора о вкладке «Настройки» 19.11 («или лагает, или идёт обновление на сервер, нужны лоадеры на кнопках», «не всё ровно сидит»). Ядро 1.15.3.

- Причина задержки: после правки окно ждало общей рассылки сервера раз в секунду и до неё показывало старое значение. Быстрые нажатия «+» считались от старого значения и давали один шаг на серию, двойной клик по переключателю ничего не менял, а «Сохранить» на мгновение возвращал в поле старый текст и оставлял его.
- Теперь правка видна сразу (`ui.Pending` ядра): переключатель, счётчик, флажок, выбор набора и срок журнала показывают новое значение, через 150 мс без ответа кнопка, переключатель и счётчик рисуют крутилку, снимаемый ник или модератор тускнеет с крутилкой вместо крестика. Сервер отвечает на каждое такое действие (пакет `ack` с номером запроса) и сразу присылает свежую вкладку, не дожидаясь рассылки. Ошибка (её текст приходит уведомлением) или молчание дольше 6 с возвращают значение сервера, на молчание уведомление «Сервер не ответил». Слишком частые действия получают отказ, а не тишину. Старый сервер без ответов: окно шлёт как раньше.
- Поля «Приветствие», «Имя сервера», «Лестница»: присланное сервером значение ложится в поле, только если его не правят; при ошибке набранный текст остаётся. «Добавить» в белом списке чистит поле только после успеха.
- Шапка: вкладки встают сразу за именем сервера, имя берёт столько места, сколько оставляют вкладки (до 130), обрезанное имя показывает подсказку. Раньше имя резалось до 40 и всё равно наезжало на «Игроки», потому что вкладки стояли на постоянном месте.
- Поиск в шапке как в окне карты: лупа всегда слева, текст и подсказка начинаются после неё, справа место под плашку «/». Раньше поле начиналось от края, и лупа лежала поверх подсказки.
- Плашки ников белого списка и модераторов: крестик по середине плашки (`Ui.chipCross`), поле ника на ровном отступе. Переключатели в рядах по середине двух строк. Врезки и «Наборы» в правой колонке встают друг под другом по своей высоте, без постоянных мест и дыры.
- Автотест `ui`: вкладка «Настройки» (снимки `helm_15_settings`, `helm_15_settings_busy`), ответ сервера на антиспам, два «+» до ответа, откат непонятой лестницы, снятие мест без ответа через 6 с.

## 0.2.3 (черновик, 19.11.2026)

Ночные проверки 19.11 (`_shared/_audit/night-tests-2026-11-19.md`, ошибки 1 и 2). Ядро 1.15.1.

- Правила при входе: модераторы и операторы не ждут принятия правил. Оператор, включивший правила, больше не остаётся без чата и действий до их принятия; окно правил само персоналу не открывается, прочитать и принять можно `/rys rules`.
- Лестница наказаний: наказание со сроком (заглушить, бан) считается, только пока действует. Истёкший бан в счёт не идёт: у игрока с предупреждением 3 дня назад и истёкшим баном следующий шаг «заглушить на 1 ч», как в макете 09. Предупреждения и «выгнать» считаются в окне 30 дней, как раньше.
- JUnit: истёкший бан и действующее наказание вне окна. Сценарий `duo` проверяет, что Alpha после включения правил не ждёт их принятия.

## 0.2.2 (черновик, 19.11.2026)

- Ядро 1.15.0: RYSHelm сообщает ядру, идёт ли модерация (назначен модератор или есть незакрытая жалоба), и кольцо «Модерация» у оператора появляется только тогда; у модератора оно есть всегда. После правки модераторов кэш ролей ядра сбрасывается сразу.

## 0.2.1 (черновик, 19.11.2026)

Разбор логики 19.11 (`_shared/_audit/logic-review-2026-11-19.md`, раздел 5, RYSHelm п. 1–8). Новых функций нет.

- Вкладка «Игроки» персоналу: в сети все, вне сети последние 200 плюс наказанные и с жалобами, поиск вне сети на сервере.
- Индекс наказаний по игроку: проверка мута на каждом сообщении больше не перебирает все наказания за всё время.
- `helm.json` и новый `players.json` без отступов, на диск пишет отдельный поток; вход и выход меняют только `players.json`. Закрытые жалобы хранятся 90 дней, их чат неделю.
- Ведро токенов на действия игрока, подписка окна не чаще раза в тик, поиск уходит на сервер через 300 мс после последней буквы.
- Окно кэширует список игроков и счётчики фильтров.
- Журнал пишет в открытый буферизованный файл, на диск раз в секунду.
- Строки чата вышедших игроков живут час.
- Раздел 9 (наборы, антиспам, белый список, «отошёл») не расширяется до ответа автора; «Наборы» в колесо по умолчанию не ставятся.

## 0.2.0 (черновик, 19.11.2026)

Остаток плана Essentials и раздел 9 «Потом».

- Карточка игрока вне сети: «К месту, где видели» (в том числе место, перенесённое из FTB Essentials). Команды `/rys admin tplast`, `tpx`, `jump`.
- Наборы: оператор собирает набор из своего инвентаря (`/rys admin kits create <имя> [once|0|30m|1d]`), игрок берёт `/rys kit <имя>` или из колеса, стартовый набор при первом входе (выключен по умолчанию). Без FTB Essentials работает и `/kit`.
- Антиспам чата (выключен по умолчанию): лимит строк, повторы, три отказа глушат на 5 минут.
- Белый список окном во вкладке «Настройки», тот же `whitelist.json`, что у `/whitelist`.
- «Отошёл» через 5 минут без дела (в списке игры и в окне), выход по простою (выключен по умолчанию), `/rys afk`.
- Окно по замерам макетов 08 и 11: шапка, поиск с подсказкой «/», столбцы таблиц ролей; левая колонка «Настроек» прокручивается.

## 0.1.0 (черновик, 19.11.2026)

Первая версия, этапы А1–А4 плана Essentials. Ядро RYSCore 1.14.0.

- Роли оператор, модератор, игрок через `perm.Roles` ядра; таблица прав `perm.Perms` для узлов всех модов семьи; 23 узла `ryshelm.*`.
- Наказания: предупреждение, заглушить, выгнать, бан со сроком в списке игры. Потолки модератора: заглушить до 1 дня, бан до 7 дней, навсегда только оператор. Лестница наказаний с подсказкой в окне.
- Журнал персонала по месяцам со сроком хранения.
- Окно «Сервер»: игроки, карточка игрока, окно наказания, правила, жалобы, журнал, роли, настройки. Кнопка в панели семьи, действия колеса ядра.
- Жалобы с местом, землёй и строками чата; уведомления модераторам и автору.
- Правила при входе, новичок, чат персонала, заморозка, наблюдение.
- Инвентарь и сундук Края игрока («только смотреть» модератору), корзина, `/kickme`, команды оператора.
- Шаг переезда `admin`: муты и место «где видели» из FTB Essentials. Пока FTB Essentials стоит, его команды не заняты, шаг не идёт.
