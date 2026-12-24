# Home-screen layouts — build plan

Source: «أجبيتي — تصميمات الشاشة الرئيسية» (PDF, 6 Dec 2026). 57 designs numbered 1–78.
Decision (Mina): build every design **and** the features they need; only the audio player (59) waits
until recordings exist. Mockups per set are in `mockups/`.

Every layout gets a light and a dark palette and follows the Auto / Light / Dark switch.

## Foundations (features the designs need)

- [x] F1 Prayer history: mark an hour prayed when its last part is reached; per-day record, today
      count, streak, month heatmap, most-prayed hour, stars. (7, 17, 18, 26, 55, 65, 76, 77)
- [x] F2 Reading progress: furthest part reached per hour today; open an hour at a given part.
      (54 continue, 58 steps)
- [x] F3 Coptic calendar: Coptic date and month names, fasts and seasons (Nativity fast, Kiahk,
      Lent, Holy Week, Apostles, Virgin, Jonah, Wednesdays/Fridays), the hymn tune, days to
      Christmas (29 Kiahk). (21, 35, 56, 67, 69, 72, 75–78)
- [ ] F4 Synaxarium: saint of the day — **needs a data source** (none in the app yet). (35)
      For now layout 35 shows the fixed feasts and monthly commemorations the Coptic calendar knows.
- [x] F5 Search: prayers, psalms and verses across all hours. (54)
- [x] F6 Conversation: local scripted chat with quick replies (short version, full prayer,
      remind me in an hour). (57)
- [ ] F7 Praying together: live count per hour and gathering members who prayed — new endpoint on
      the Cloudflare worker (needs deploying). (62)
      For now layout 62 shows the user's own progress and their coming gatherings, with no live count.
- [x] F8 Sensors: compass towards the east (13), shake for snow (72).
- [x] F9 Season: snow overlay and automatic Christmas look during the Nativity fast. (74)
- [x] F10 Favourites, share and greeting card share. (53, 76)

## Infrastructure

- [x] Layout picker grouped by set, with live miniature previews instead of hand-drawn thumbnails.
- [x] Each layout: enum entry, Arabic + English title and description, light and dark palette.

## Layouts

| Set | # | Enum | Status |
|---|---|---|---|
| 1 | 1 iconostasis · 2 day path · 5 manuscript · 6 sun arc | ICONOSTASIS, DAY_PATH, MANUSCRIPT, SUN_ARC | done |
| 2 | 7 time ring · 8 changing sky · 10 picture & verse · 12 stained glass · 13 east compass · 16 Coptic cross | TIME_RING, CHANGING_SKY, PICTURE_VERSE, STAINED_GLASS, EAST_COMPASS, COPTIC_CROSS | done |
| 3 | 17 day journey · 18 bento · 19 day & night · 20 hour pictures · 21 poster · 24 coverflow · 25 stories · 26 frosted glass | DAY_JOURNEY, BENTO, DAY_NIGHT, HOUR_PICTURES, POSTER, COVERFLOW, STORIES, FROSTED_GLASS | done |
| 4 | 27 Coptic icon · 29 sanctuary lamps · 30 Coptic & Arabic · 32 monastery domes · 33 censer · 34 Coptic textile · 35 Synaxarium · 36 church dome | COPTIC_ICON, SANCTUARY_LAMPS, COPTIC_ARABIC, MONASTERY_DOMES, CENSER, COPTIC_TEXTILE, SYNAXARIUM, CHURCH_DOME | done |
| 5 | 37 Agpeya book · 39 cave church · 40 bell tower · 41 Coptic numerals · 42 palm branch · 44 Hanging Church · 45 Holy Family · 46 sanctuary curtain | AGPEYA_BOOK, CAVE_CHURCH, BELL_TOWER, COPTIC_NUMERALS, PALM_BRANCH, HANGING_CHURCH, HOLY_FAMILY, SANCTUARY_CURTAIN | done |
| 6 | 48 lectern · 49 thumb index · 50 salvation events · 53 full screen · 54 search first · 55 prayer map · 56 quiet night | LECTERN, THUMB_INDEX, SALVATION_EVENTS, FULL_SCREEN, SEARCH_FIRST, PRAYER_MAP, QUIET_NIGHT | done |
| 7 | 65 kids · 66 large text (57 conversation, 58 prayer steps and 62 pray together removed by the owner, 59 audio later) | KIDS, LARGE_TEXT | done |
| 8 | 67 Bethlehem cave · 69 Kiahk nights · 70 Christmas tree | BETHLEHEM_CAVE, KIAHK_NIGHTS, CHRISTMAS_TREE | done |
| 9 | 72 snow globe · 73 frosted window · 74 snow mode | SNOW_GLOBE, FROSTED_WINDOW, SNOW_MODE | done |
| 10 | 75 Bethlehem village · 76 greeting card · 77 steps in the snow · 78 snowflake | BETHLEHEM_VILLAGE, GREETING_CARD, SNOW_STEPS, SNOWFLAKE | done |

## Notes from the PDF to check before shipping

- Arabic counts ("%d يوم", "%d شموع" and the like) are plain strings; Android plurals would give
  correct Arabic forms for 1, 2 and 3–10.

- 30, 41: Coptic hour names and letter numerals need review.
- 45: Holy Family route stops are simplified.
- 50: the salvation event matched to each hour needs checking.
