# Lamma

<!-- brain:begin -->
## الدماغ
- ابدأ بقراءة: CLAUDE.md، .claude/session-handoff.md، docs/repo-map.md فقط. لا مسح للريبو.
- الدستور الكامل (سلّم T0–T3، الكشّاف، بصمة بشرية) يُحمَّل تلقائياً عند بداية الجلسة من sajed-brain/CHARTER.md.
- قبل إنشاء أي رمز: `grep -i <اسم> docs/symbol-index.tsv` ثم أعد الاستخدام.
- فحص: `python3 .claude/brain_hooks.py scout` ← docs/scout-report.md.
- نهاية الجلسة: handoff + repo-map + `python3 .claude/brain_hooks.py learn ...`.
- حدود النظام إلزامية: لا محتوى تحت شريط الحالة ولا تحت أزرار/إيماءات التنقل؛ لكل شريط حزام صلب منفصل (Flutter: `SystemBarsFrame` في `MaterialApp.builder`؛ Compose: أحزمة `WindowInsets.statusBars/navigationBars`؛ ويب: `env(safe-area-inset-*)`). افحصها وأصلحها في أي بناء أو مراجعة أو تحسين للواجهة دون انتظار طلب. التفاصيل: sajed-brain/features/system-bars.md.
<!-- brain:end -->
