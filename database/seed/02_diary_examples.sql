-- 仅手工导入一次。已有任意记录的日期（含私密草稿）整天跳过。
SET NAMES utf8mb4;
START TRANSACTION;

SET @import_rain_day = (SELECT COUNT(*) FROM blog.diary_entries WHERE entry_date = '2026-12-08');
INSERT INTO blog.diary_entries (entry_date, title, body, status, revision)
SELECT '2026-12-08', '雨停以后', '', 'draft', 1 FROM DUAL WHERE @import_rain_day = 0;

INSERT INTO blog.diary_notes (id, entry_date, recorded_at, body, status, revision)
SELECT REPLACE(UUID(), '-', ''), '2026-12-08', n.recorded_at, n.body, 'published', 1
FROM (
    SELECT '2026-12-08 08:42:00' AS recorded_at, '醒得比闹钟早。听了会儿雨，又把手缩回被子里。' AS body
    UNION ALL SELECT '2026-12-08 13:16:00', '午后的雨停了，出门时没带伞。沿着林子里的小路走了一段，鞋底沾了泥，袖口也被枝叶蹭湿。拐过弯，阳光正好落在地上。

![阳光穿过树干，照亮林间小路](diary-art:forest)'
    UNION ALL SELECT '2026-12-08 18:05:00', '回来的路上买了一袋热栗子。过马路时剥开一颗，才想起来，这大概是今年冬天第一次在外面站着吃东西。🌰'
) AS n
WHERE @import_rain_day = 0;

INSERT INTO blog.diary_entries (entry_date, title, body, status, revision)
SELECT d.entry_date, d.title, d.body, 'published', 1
FROM (
    SELECT '2026-12-07' AS entry_date, '一页空白' AS title, '给新本子写了日期，然后就把它合上了。原本想抄一段喜欢的句子，翻了两本书，没挑到想放在第一页的那一句。

晚上洗杯子的时候，又想起那页空白。留着也好。今天本来也没有非记不可的事。

![笔记本](diary-art:notebook)' AS body
    UNION ALL SELECT '2026-12-04', '走到河边', '下班后走了另一条路。河边的人不多，有人在遛狗，有人提着刚买的菜。桥底风大，走过了才想起把围巾系紧。

站在栏杆边看了一会儿水。等路灯亮起来，才掉头往家走。

![河边](diary-art:river)'
    UNION ALL SELECT '2026-11-29', '街角的花店', '花店门口的黑板换了字，写着「今天有小雏菊」。进去挑了一小把，老板多给了一枝，说反正也插不进原来的瓶子。

回家找不到花瓶，就剪短了插在玻璃杯里。放在窗台上，刚够阳光照到。

![小雏菊](diary-art:flowers)'
    UNION ALL SELECT '2026-11-25', '晚间的灯', '晚上只开了桌边那盏灯。把凉掉的茶倒了，换了一杯热水，翻完前两天读到一半的那一章。

关灯前听见楼下有人拉上卷帘门。今天到这里就结束了，剩下的事明天再说。

![台灯](diary-art:lamp)'
) AS d
LEFT JOIN blog.diary_entries existing ON existing.entry_date = d.entry_date
WHERE existing.entry_date IS NULL;

COMMIT;
