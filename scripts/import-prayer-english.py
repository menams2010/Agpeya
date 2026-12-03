"""Import the reviewed English prayer texts into the bilingual agpeya.db."""

import argparse
from pathlib import Path
import re
import sqlite3
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[1]
REVISION = "00a4a8c4d66572c4175e7c21eb8a4b5a28c357c0"
SOURCE = f"https://github.com/michaelfarah27/AgpeyaXMLFiles/tree/{REVISION}"
SUPPLEMENTS = {
    "after_eating": (
        "Prayer After Meals",
        """We thank You, O Lord God Almighty, for You have prepared this table for us,
as a sign of Your love for us, Your servants, who have received the good things of the earth.

We ask You, our Master, to multiply what remains, as You blessed the five loaves and the two fish
with which You fed great crowds in the wilderness.

Be a help and strength to all of us who have shared this food, to those who have shown us mercy,
to those who have served us, and to Your servants who have sat at table with us.

Grant them Your rewards, full of salvation, and repay them for their labors.

For Your holy name is blessed and full of glory, O Father, Son, and Holy Spirit,
now and always and forever. Amen.""",
    ),
    "yearly": (
        "Supplication from the Annual Psalmody",
        """Our Lord Jesus Christ, who bears the sin of the world, count us among Your sheep
at Your right hand. When You come at Your awesome second appearing, may we not hear with trembling,
"I do not know you." Rather, make us worthy to hear the joyful voice of Your compassion crying out,
"Come to Me, you blessed of My Father; inherit the life that lasts forever."

The martyrs come bearing their sufferings, and the righteous come bearing their virtues.
The Son of God comes in His glory and the glory of His Father, and rewards each one according to his deeds.

O Christ, Word of the Father, the only God, give us Your peace, full of all joy,
as You gave it to Your holy apostles. Say to us as You said to them, "My peace I give to you.
My peace, the peace I received from My Father, I leave with you, from now and forever."

O angel of this day, who flies on high with this praise, remember us before the Lord,
that He may forgive us our sins. Heal the sick, O Lord, and grant rest to those who have fallen asleep.
Help our brothers and sisters who are in distress, O Lord, and help us.

May God bless us, and may we bless His holy name. At all times His praise is continually in our mouths.
Blessed are the Father, the Son, and the Holy Spirit, the perfect Trinity.
We worship Him and glorify Him. Amen.""",
    ),
    "before_exam": (
        "Prayer Before an Examination",
        """My Lord Jesus Christ, I thank You for helping me turn to You in times of trouble.
You said to me, "Call upon Me in the day of trouble; I will deliver you, and you shall glorify Me."

O Lord, I cry to You: grant me wisdom and understanding, so that this examination may be easier for me.
Give me the ability to understand the questions, and remind me of what I have learned.
Grant me grace to pass through this trial in peace. Give me deep peace,
and bless the time I spend in the examination room.

My Lord Jesus Christ, I beg You to grant me favor in the eyes of the teachers and examiners.
My Lord, I am a sinner; throughout the year I have pleased neither You nor myself.
Yet I ask You not to deal with me according to my wrongs, but according to Your kindness and compassion.
O Lord, You said, "Ask, and it will be given to you; seek, and you will find;
knock, and it will be opened to you."

Here I am, O Lord, asking of You and knocking at the door of Your mercy.
Do not reject my prayer, for You said, "Whoever comes to Me I will never cast out."
Answer us through the intercessions of the holy Virgin Mary, Your angels, and all Your saints. Amen.

Hear us as we say to You with thanksgiving, "Our Father who art in heaven..." """,
    ),
}

HOUR_TITLES = {
    "Prime": "The First Hour",
    "Terce": "The Third Hour",
    "Sext": "The Sixth Hour",
    "None": "The Ninth Hour",
    "Vespers": "The Eleventh Hour",
    "Compline": "The Twelfth Hour",
    "Midnight_1": "Midnight Prayer - First Service",
    "Midnight_2": "Midnight Prayer - Second Service",
    "Midnight_3": "Midnight Prayer - Third Service",
    "Viel": "The Veil Prayers",
    **{key: title for key, (title, _) in SUPPLEMENTS.items()},
    "contrition": "Prayer of Repentance",
    "before_confession": "Prayer Before Confession",
    "after_confession": "Prayer After Confession",
    "before_communion": "Prayer Before Holy Communion",
    "after_communion": "Prayer After Holy Communion",
    "before_eating": "Prayer Before Meals",
    "consultation": "Prayer for God's Guidance",
}


def clean(text):
    return re.sub(r"\n{3,}", "\n\n", "\n".join(line.strip() for line in text.splitlines())).strip()


def build_pack(source_dir):
    connection = sqlite3.connect(f"{(ROOT / 'app/src/main/assets/agpeya.db').as_uri()}?mode=ro", uri=True)
    try:
        keys = {row[0] for row in connection.execute("SELECT DISTINCT prayer_key FROM prayers_order")}
        groups = {row[0] for row in connection.execute("SELECT DISTINCT prayer FROM prayers_order")}
    finally:
        connection.close()
    if groups != HOUR_TITLES.keys():
        raise ValueError(f"Prayer groups changed: {groups ^ HOUR_TITLES.keys()}")

    hours = {}
    for hour in [
        "FirstHour", "ThirdHour", "SixthHour", "NinthHour", "EleventhHour",
        "TwelfthHour", "VeilPrayers", "MidnightPrayers", "OtherPrayers",
    ]:
        arabic = ET.parse(source_dir / f"Arabic-{hour}.xml").getroot().findall("prayer")
        english = ET.parse(source_dir / f"English-{hour}.xml").getroot().findall("prayer")
        if len(arabic) != len(english):
            raise ValueError(f"Unpaired XML sections in {hour}")
        hours[hour] = list(zip(arabic, english))

    def entry(hour, index, expected_title):
        english = hours[hour][index][1]
        title = clean(english.findtext("title", ""))
        content = clean(english.findtext("content", ""))
        if title != expected_title or not content:
            raise ValueError(f"Source changed at {hour}:{index}: {title}")
        return {
            "title": title,
            "content": content,
            "provenance": f"English-{hour}.xml, prayer {index + 1}",
        }

    result = {}

    def put(key, value):
        if key in result:
            raise ValueError(f"Duplicate mapping: {key}")
        result[key] = value

    def combine(title, *parts):
        return {
            "title": title,
            "content": "\n\n".join(part["content"] for part in parts),
            "provenance": "; ".join(part["provenance"] for part in parts),
        }

    for key in sorted(keys):
        if not key.startswith("psalm_") or key in {"psalm_118", "psalm_118_from_20"}:
            continue
        # This legacy database key contains Psalm 56, not Psalm 65.
        number = 56 if key == "psalm_65" else int(key.removeprefix("psalm_"))
        matches = []
        for hour, pairs in hours.items():
            for index, (arabic, english) in enumerate(pairs):
                title = clean(arabic.findtext("title", ""))
                digits = re.search(r"\d+", title)
                is_psalm = title.startswith("\u0645\u0632\u0645\u0648\u0631 ")
                is_fifty = title == "\u0627\u0644\u0645\u0632\u0645\u0648\u0631 \u0627\u0644\u062e\u0645\u0633\u0648\u0646"
                if (is_psalm and digits and int(digits[0]) == number) or (number == 50 and is_fifty):
                    matches.append(entry(hour, index, clean(english.findtext("title", ""))))
        if not matches:
            raise ValueError(f"No source psalm for {key}")
        # Repeated psalms occasionally include service-specific closing responses;
        # the first occurrence in liturgical hour order supplies the shared text.
        translated = matches[0]
        western_number = translated["title"].removeprefix("Psalm ")
        translated["title"] = f"Psalm {number}" + (
            f" ({western_number})" if western_number != str(number) else ""
        )
        put(key, translated)

    for key, start in [("psalm_118", 1), ("psalm_118_from_20", 20)]:
        parts = [
            entry("MidnightPrayers", 15 + part, f"Psalm 119 - Part {part}")
            for part in range(start, 23)
        ]
        for part, value in zip(range(start, 23), parts):
            value["content"] = f"({part}) {value['content']}"
        title = "Psalm 118 (119)" if start == 1 else "Psalm 118 (119) - Parts 20-22"
        put(key, combine(title, *parts))

    put("lords_prayer", combine(
        "Introductory Prayer and the Lord's Prayer",
        entry("FirstHour", 0, "Introductory Prayer"),
        entry("FirstHour", 1, "The Lord's Prayer"),
    ))
    for key, index, title in [
        ("prayer_of_thanks", 2, "The Thanksgiving Prayer"),
        ("prime_gospel", 27, "The Gospel (John 1:1-17)"),
        ("prime_pieces", 28, "The Litanies"),
        ("gloria", 29, "The Gloria"),
        ("holy_god", 30, "The Trisagion"),
        ("hail_you", 31, "Praises to St Mary"),
        ("creed_strart", 32, "Intoduction to the Creed"),
        ("faith_creed", 33, "The Creed"),
        ("holy3", 34, "Holy, Holy, Holy"),
        ("prayers_final", 37, "The Concluding Prayer"),
    ]:
        put(key, entry("FirstHour", index, title))
    result["creed_strart"]["title"] = "Introduction to the Creed"
    put("prime_absolution", combine(
        "The Absolutions",
        entry("FirstHour", 35, "The Absolution"),
        entry("FirstHour", 36, "Another Absolution"),
    ))
    put("kneel_down", combine(
        "Come, Let Us Worship",
        entry("FirstHour", 4, "Come, Let Us Worship"),
        entry("FirstHour", 5, "The Pauline (Ephesians 4:1-5)"),
        entry("FirstHour", 6, "Our Orthodox Faith"),
    ))

    for prefix, hour, intro_index, gospel_index, gospel_title, absolution_index in [
        ("prime", "FirstHour", 7, 27, "The Gospel (John 1:1-17)", 35),
        ("terce", "ThirdHour", 4, 17, "The Gospel (John 14:26-15:4)", 20),
        ("sext", "SixthHour", 4, 17, "The Gospel (Matthew 5:1-16)", 20),
        ("none", "NinthHour", 4, 17, "The Gospel", 20),
        ("vespers", "EleventhHour", 4, 17, "The Gospel (Luke 4:38-41)", 20),
        ("compline", "TwelfthHour", 4, 17, "The Gospel (Luke 2:25-32)", 24),
        ("viel", "VeilPrayers", 4, 36, "The Gospel (John 6:15-23)", 42),
    ]:
        intro = entry(hour, intro_index, "Introduction")
        intro["title"] = "Introduction to " + HOUR_TITLES[
            {"prime": "Prime", "terce": "Terce", "sext": "Sext", "none": "None",
             "vespers": "Vespers", "compline": "Compline", "viel": "Viel"}[prefix]
        ]
        put("compline_strart" if prefix == "compline" else prefix + "_start", intro)
        if prefix == "prime":
            continue
        put(prefix + "_gospel", entry(hour, gospel_index, gospel_title))
        put(prefix + "_absolution", entry(hour, absolution_index, "The Absolution"))
        litanies = entry(hour, gospel_index + 1, "The Litanies")
        if prefix == "compline":
            marker = "Lord, by Your grace protect us this night from sin."
            if litanies["content"].count(marker) != 1:
                raise ValueError("Cannot split Compline litanies from Graciously Accord")
            litanies["content"], accord = litanies["content"].split(marker)
            litanies["content"] = litanies["content"].strip()
            put("accord_o_lord", {
                "title": "Graciously Accord, O Lord",
                "content": marker + accord,
                "provenance": litanies["provenance"] + ", concluding hymn",
            })
        put(prefix + "_pieces", litanies)

    put("children_of_the_light", combine(
        "Rise, Children of Light",
        entry("MidnightPrayers", 3, "Rise Children Of Light"),
        entry("MidnightPrayers", 4, "Psalm 134"),
        entry("MidnightPrayers", 5, "Let My Supplication..."),
        entry("MidnightPrayers", 6, "Glory Be To The Father..."),
    ))
    for service, index, title in [
        (1, 38, "The Gospel (Matthew 25:1-13)"),
        (2, 51, "The Gospel (Luke 7:36-50)"),
        (3, 66, "The Gospel (Luke 12:32-46)"),
    ]:
        intro = entry("MidnightPrayers", 7, "Introduction")
        ordinal = {1: "First", 2: "Second", 3: "Third"}[service]
        intro["title"] = f"Introduction to the {ordinal} Midnight Service"
        intro["content"] = intro["content"].replace(
            "The Midnight Prayer", f"The {ordinal} Service of the Midnight Prayer", 1
        )
        intro["content"] += (
            "\n\n" + entry("FirstHour", 7, "Introduction")["content"].split("\n\n")[-1]
        )
        intro["provenance"] += "; English-FirstHour.xml, prayer 8; service label adapted to canonical section"
        put(f"midnight_{service}_start", intro)
        put(f"midnight_{service}_gospel", entry("MidnightPrayers", index, title))
        put(f"midnight_{service}_pieces", entry("MidnightPrayers", index + 1, "The Litanies"))
    put("midnight_gospel", entry("MidnightPrayers", 69, "The Gospel (Luke 2:29-32)"))
    put("midnight_absolution", entry("MidnightPrayers", 72, "The Absolution"))
    for index, (key, title) in enumerate([
        ("before_communion", "Prayer Before Holy Communion"),
        ("after_communion", "Prayer After Holy Communion"),
        ("contrition", "Prayer of Repentance"),
        ("before_confession", "Prayer Before Confession"),
        ("after_confession", "Prayer After Confession"),
        ("before_eating", "Prayer Before Meals"),
        ("consultation", "Prayer for God\u2019s Guidance"),
        ("priest_absolution", "The Priest's Absolution"),
    ]):
        put(key, entry("OtherPrayers", index, title))
    for key, (title, content) in SUPPLEMENTS.items():
        put(key, {
            "title": title,
            "content": "\n\n".join(" ".join(part.split()) for part in content.split("\n\n")),
            "provenance": "New English translation of the app's bundled Arabic text; not from AgpeyaXMLFiles",
        })
    if result.keys() != keys:
        raise ValueError(f"Incomplete or unexpected sections: {result.keys() ^ keys}")
    for key, section in result.items():
        if not section["title"].strip() or not section["content"].strip():
            raise ValueError(f"Empty English section: {key}")
        if re.search(r"[\u0600-\u06ff]", section["title"] + section["content"]):
            raise ValueError(f"Untranslated Arabic in English section: {key}")
    return {
        "version": 1,
        "language": "ENGLISH",
        "source": SOURCE,
        "permission": "App maintainer confirmed permission to redistribute the source translations on 2026-12-03.",
        "attribution": "English prayer texts: michaelfarah27/AgpeyaXMLFiles. See per-section provenance for adaptations and supplements.",
        "numbering": "Septuagint psalm number first; source English number or verse range in parentheses when different.",
        "prayerTitles": HOUR_TITLES,
        "sections": dict(sorted(result.items())),
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source_dir", type=Path, help="Directory containing the 18 paired XML files at the documented revision")
    parser.add_argument("--check", action="store_true", help="Verify bundled output without changing it")
    args = parser.parse_args()
    pack = build_pack(args.source_dir)
    output = ROOT / "app/src/main/assets/agpeya.db"
    metadata = {key: str(value) for key, value in pack.items() if key not in {"sections", "prayerTitles"}}
    if args.check:
        connection = sqlite3.connect(f"{output.as_uri()}?mode=ro", uri=True)
        try:
            sections = {
                key: {"title": title, "content": content, "provenance": provenance}
                for key, title, content, provenance in connection.execute(
                    "SELECT prayer_key, title_en, content_en, provenance_en FROM prayers "
                    "WHERE prayer_key IN (SELECT prayer_key FROM prayers_order)"
                )
            }
            if (
                sections != pack["sections"]
                or dict(connection.execute("SELECT prayer, title FROM prayer_titles_en")) != pack["prayerTitles"]
                or dict(connection.execute("SELECT key, value FROM translation_metadata")) != metadata
                or connection.execute("PRAGMA user_version").fetchone()[0] != 2
            ):
                raise ValueError("Bundled database differs from the reviewed import")
        finally:
            connection.close()
    else:
        connection = sqlite3.connect(output)
        try:
            with connection:
                columns = {row[1] for row in connection.execute("PRAGMA table_info(prayers)")}
                for column in ["title_en", "content_en", "provenance_en"]:
                    if column not in columns:
                        connection.execute(f"ALTER TABLE prayers ADD COLUMN {column} TEXT NOT NULL DEFAULT ''")
                connection.execute(
                    "CREATE TABLE IF NOT EXISTS prayer_titles_en "
                    "(prayer TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL)"
                )
                connection.execute(
                    "CREATE TABLE IF NOT EXISTS translation_metadata "
                    "(key TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL)"
                )
                for key, section in pack["sections"].items():
                    changed = connection.execute(
                        "UPDATE prayers SET title_en=?, content_en=?, provenance_en=? WHERE prayer_key=?",
                        (section["title"], section["content"], section["provenance"], key),
                    ).rowcount
                    if changed != 1:
                        raise ValueError(f"Cannot uniquely match prayer: {key}")
                connection.execute("DELETE FROM prayer_titles_en")
                connection.executemany("INSERT INTO prayer_titles_en VALUES (?, ?)", pack["prayerTitles"].items())
                connection.execute("DELETE FROM translation_metadata")
                connection.executemany("INSERT INTO translation_metadata VALUES (?, ?)", metadata.items())
                # Room validates the updated schema on first open and installs its identity hash.
                connection.execute("DROP TABLE IF EXISTS room_master_table")
                connection.execute("PRAGMA user_version = 2")
            if connection.execute("PRAGMA integrity_check").fetchone()[0] != "ok":
                raise ValueError("Imported database failed integrity check")
        finally:
            connection.close()
    print(f"{'Verified' if args.check else 'Imported'} {len(pack['sections'])} sections across {len(pack['prayerTitles'])} prayer groups")


if __name__ == "__main__":
    main()
