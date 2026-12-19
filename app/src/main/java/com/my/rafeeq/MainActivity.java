package com.my.rafeeq;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.icu.util.IslamicCalendar;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    private SharedPreferences prefs;
    private boolean isSilentMode = false;
    private int waterCups = 0;
    private final int targetCups = 8;
    private int salawatCount = 0;

    private boolean isBreathing = false;
    private Handler breathHandler = new Handler(Looper.getMainLooper());
    private ObjectAnimator breathAnimator;
    private TextView tvBreathCircle;
    private TextView tvBreathGuide;
    private Button btnStartBreath;

    private final String[] hijriMonths = {
        "مُحَرَّم", "صَفَر", "رَبِيع الأَوَّل", "رَبِيع الآخِر",
        "جُمَادَى الأُولَى", "جُمَادَى الآخِرَة", "رَجَب", "شَعْبَان",
        "رَمَضَان المُبَارَك", "شَوَّال", "ذُو القَعْدَة", "ذُو الحِجَّة"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("RafeeqPrefs", MODE_PRIVATE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }

        String todayKey = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        String savedDay = prefs.getString("last_day", "");
        if (!todayKey.equals(savedDay)) {
            prefs.edit().putString("last_day", todayKey)
                        .putInt("water_cups", 0)
                        .putInt("salawat_count", 0).apply();
        }

        isSilentMode = prefs.getBoolean("silent_mode", false);
        waterCups = prefs.getInt("water_cups", 0);
        salawatCount = prefs.getInt("salawat_count", 0);

        buildModernUI();
        scheduleDefaultDailyReminders();
    }

    private void buildModernUI() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setBackgroundColor(Color.parseColor("#0B131E"));
        scrollView.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(36, 44, 36, 60);

        // 1. الشريط العلوي (الترحيب + زر الوضع الصامت + زر تجربة الإشعار)
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(0, 0, 0, 28);

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvAppTitle = new TextView(this);
        tvAppTitle.setText("الرفيق اليومي ✨");
        tvAppTitle.setTextColor(Color.parseColor("#FFFFFF"));
        tvAppTitle.setTextSize(24);
        tvAppTitle.setTypeface(null, Typeface.BOLD);

        TextView tvSubTitle = new TextView(this);
        tvSubTitle.setText("توازن روحك وصحتك في كل ساعة");
        tvSubTitle.setTextColor(Color.parseColor("#94A3B8"));
        tvSubTitle.setTextSize(13);

        titleBox.addView(tvAppTitle);
        titleBox.addView(tvSubTitle);

        final TextView btnSilent = new TextView(this);
        updateSilentButtonUI(btnSilent);
        btnSilent.setTextSize(14);
        btnSilent.setTypeface(null, Typeface.BOLD);
        btnSilent.setPadding(24, 16, 24, 16);
        btnSilent.setOnClickListener(v -> {
            isSilentMode = !isSilentMode;
            prefs.edit().putBoolean("silent_mode", isSilentMode).apply();
            updateSilentButtonUI(btnSilent);
            Toast.makeText(this, isSilentMode ? "تم تفعيل الوضع الصامت للإشعارات 🔕" : "تم تفعيل رنة الجرس للإشعارات 🔔", Toast.LENGTH_SHORT).show();
        });

        topBar.addView(titleBox);
        topBar.addView(btnSilent);
        root.addView(topBar);
        // 2. بطاقة التقويم الهجري والمواسم الإيمانية (رجب -> شعبان -> رمضان)
        LinearLayout hijriCard = createModernCard("#132A2E", "#1E4D4F");
        IslamicCalendar hijriCal = new IslamicCalendar();
        int hDay = hijriCal.get(IslamicCalendar.DAY_OF_MONTH);
        int hMonthIdx = hijriCal.get(IslamicCalendar.MONTH);
        int hYear = hijriCal.get(IslamicCalendar.YEAR);
        String monthName = (hMonthIdx >= 0 && hMonthIdx < 12) ? hijriMonths[hMonthIdx] : "رَجَب";

        TextView tvHijriHeader = new TextView(this);
        tvHijriHeader.setText("🌙  " + hDay + " " + monthName + " " + hYear + " هـ");
        tvHijriHeader.setTextColor(Color.parseColor("#FCD34D"));
        tvHijriHeader.setTextSize(19);
        tvHijriHeader.setTypeface(null, Typeface.BOLD);
        tvHijriHeader.setGravity(Gravity.CENTER);

        TextView tvSeasonMsg = new TextView(this);
        tvSeasonMsg.setTextColor(Color.parseColor("#E2E8F0"));
        tvSeasonMsg.setTextSize(14);
        tvSeasonMsg.setLineSpacing(8f, 1.15f);
        tvSeasonMsg.setGravity(Gravity.CENTER);
        tvSeasonMsg.setPadding(0, 14, 0, 16);

        if (hMonthIdx == 6) {
            int daysToRamadan = (30 - hDay) + 30;
            tvSeasonMsg.setText("نحن في شهر رجب الحرام (موسم الغرس) 🌱\nالمطلوب منك: الإكثار من الاستغفار، صيام الاثنين والخميس، والتهيؤ النفسي للعبادة.\n⏳ متبقي تقريباً " + daysToRamadan + " يوماً على رمضان المبارك!");
        } else if (hMonthIdx == 7) {
            int daysToRamadan = (30 - hDay);
            tvSeasonMsg.setText("نحن في شهر شعبان (موسم السقي ورفع الأعمال) 🌿\nالمطلوب منك: تعويد النفس على تلاوة القرآن وقيام الليل.\n⏳ متبقي " + daysToRamadan + " يوماً لاستقبال رمضان!");
        } else if (hMonthIdx == 8) {
            tvSeasonMsg.setText("مبارك عليك شهر رمضان المبارك (موسم الحصاد) ✨\nالمطلوب منك: تنظيم الماء بين الإفطار والسحور، حفظ اللسان، وختم القرآن.");
        } else {
            tvSeasonMsg.setText("استثمر أيامك بالطاعة والصلاة على النبي ﷺ، واستعد للمواسم المباركة القادمة.");
        }

        Button btnTestNotif = createActionButton("تجربة إشعار رأس الشاشة الآن 🔔", "#F59E0B", "#0B131E");
        btnTestNotif.setOnClickListener(v -> triggerInstantTestNotification());

        hijriCard.addView(tvHijriHeader);
        hijriCard.addView(tvSeasonMsg);
        hijriCard.addView(btnTestNotif);
        root.addView(hijriCard);

        // 3. بطاقة تمرين التنفس التفاعلي (Breathwork)
        LinearLayout breathCard = createModernCard("#151F30", "#283854");
        TextView tvBreathTitle = new TextView(this);
        tvBreathTitle.setText("🌬️ تمرين التنفس والهدوء العميق");
        tvBreathTitle.setTextColor(Color.parseColor("#38BDF8"));
        tvBreathTitle.setTextSize(17);
        tvBreathTitle.setTypeface(null, Typeface.BOLD);
        tvBreathTitle.setGravity(Gravity.CENTER);

        tvBreathGuide = new TextView(this);
        tvBreathGuide.setText("يخفف التوتر والقلق ويهيئ جسمك للنوم العميق");
        tvBreathGuide.setTextColor(Color.parseColor("#CBD5E1"));
        tvBreathGuide.setTextSize(13);
        tvBreathGuide.setGravity(Gravity.CENTER);
        tvBreathGuide.setPadding(0, 8, 0, 24);

        tvBreathCircle = new TextView(this);
        tvBreathCircle.setText("ابدأ");
        tvBreathCircle.setTextColor(Color.parseColor("#FFFFFF"));
        tvBreathCircle.setTextSize(18);
        tvBreathCircle.setTypeface(null, Typeface.BOLD);
        tvBreathCircle.setGravity(Gravity.CENTER);
        GradientDrawable circleShape = new GradientDrawable();
        circleShape.setShape(GradientDrawable.OVAL);
        circleShape.setColor(Color.parseColor("#0284C7"));
        circleShape.setStroke(6, Color.parseColor("#7DD3FC"));
        tvBreathCircle.setBackground(circleShape);
        LinearLayout.LayoutParams circleParams = new LinearLayout.LayoutParams(210, 210);
        circleParams.gravity = Gravity.CENTER;
        circleParams.setMargins(0, 12, 0, 28);
        tvBreathCircle.setLayoutParams(circleParams);

        btnStartBreath = createActionButton("بدء جلسة التنفس (شهيق / زفير)", "#0284C7", "#FFFFFF");
        btnStartBreath.setOnClickListener(v -> toggleBreathingExercise());

        breathCard.addView(tvBreathTitle);
        breathCard.addView(tvBreathGuide);
        breathCard.addView(tvBreathCircle);
        breathCard.addView(btnStartBreath);
        root.addView(breathCard);
        // 4. بطاقة شرب الماء اليومي
        LinearLayout waterCard = createModernCard("#112233", "#1D4ED8");
        TextView tvWaterTitle = new TextView(this);
        tvWaterTitle.setText("💧 متابعة شرب الماء اليومي");
        tvWaterTitle.setTextColor(Color.parseColor("#60A5FA"));
        tvWaterTitle.setTextSize(17);
        tvWaterTitle.setTypeface(null, Typeface.BOLD);

        final TextView tvWaterStatus = new TextView(this);
        tvWaterStatus.setText("شربت اليوم: " + waterCups + " من " + targetCups + " أكواب (" + (waterCups * 250) + " مل)");
        tvWaterStatus.setTextColor(Color.parseColor("#E2E8F0"));
        tvWaterStatus.setTextSize(14);
        tvWaterStatus.setPadding(0, 10, 0, 14);

        final ProgressBar waterProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        waterProgress.setMax(targetCups);
        waterProgress.setProgress(waterCups);
        LinearLayout.LayoutParams progParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 24);
        progParams.setMargins(0, 0, 0, 18);
        waterProgress.setLayoutParams(progParams);

        Button btnAddWater = createActionButton("+ شربت كوب ماء الآن (250 مل) 🥤", "#2563EB", "#FFFFFF");
        btnAddWater.setOnClickListener(v -> {
            waterCups++;
            prefs.edit().putInt("water_cups", waterCups).apply();
            tvWaterStatus.setText("شربت اليوم: " + waterCups + " من " + targetCups + " أكواب (" + (waterCups * 250) + " مل)");
            waterProgress.setProgress(Math.min(waterCups, targetCups));
            Toast.makeText(this, "صحة وعافية! تم تسجيل كوب ماء 💧", Toast.LENGTH_SHORT).show();
        });

        waterCard.addView(tvWaterTitle);
        waterCard.addView(tvWaterStatus);
        waterCard.addView(waterProgress);
        waterCard.addView(btnAddWater);
        root.addView(waterCard);

        // 5. بطاقة الصلاة على النبي ﷺ والأذكار اليومية
        LinearLayout salawatCard = createModernCard("#1F1B2E", "#5B21B6");
        TextView tvSalawatTitle = new TextView(this);
        tvSalawatTitle.setText("📿 ورد الصلاة على النبي ﷺ");
        tvSalawatTitle.setTextColor(Color.parseColor("#C4B5FD"));
        tvSalawatTitle.setTextSize(17);
        tvSalawatTitle.setTypeface(null, Typeface.BOLD);

        final TextView tvSalawatSub = new TextView(this);
        tvSalawatSub.setText("اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ\nعدد صلواتك اليوم: " + salawatCount);
        tvSalawatSub.setTextColor(Color.parseColor("#EDE9FE"));
        tvSalawatSub.setTextSize(15);
        tvSalawatSub.setLineSpacing(8f, 1.15f);
        tvSalawatSub.setPadding(0, 10, 0, 16);

        Button btnAddSalawat = createActionButton("صلَّى اللهُ عليهِ وسلَّم (+1) ✨", "#7C3AED", "#FFFFFF");
        btnAddSalawat.setOnClickListener(v -> {
            salawatCount++;
            prefs.edit().putInt("salawat_count", salawatCount).apply();
            tvSalawatSub.setText("اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ\nعدد صلواتك اليوم: " + salawatCount);
            vibrateGentle(30);
        });

        salawatCard.addView(tvSalawatTitle);
        salawatCard.addView(tvSalawatSub);
        salawatCard.addView(btnAddSalawat);
        root.addView(salawatCard);

        // 6. بطاقة تنظيم أوقات اليوم (الصلاة + الوجبات + النوم)
        LinearLayout scheduleCard = createModernCard("#161E29", "#334155");
        TextView tvSchedTitle = new TextView(this);
        tvSchedTitle.setText("⏰ جدول حياتك وتنبيهات رأس الشاشة");
        tvSchedTitle.setTextColor(Color.parseColor("#34D399"));
        tvSchedTitle.setTextSize(17);
        tvSchedTitle.setTypeface(null, Typeface.BOLD);
        tvSchedTitle.setPadding(0, 0, 0, 14);
        scheduleCard.addView(tvSchedTitle);

        scheduleCard.addView(createScheduleItemRow("🕌 تنبيهات الصلوات الخمس", "Fajr 05:10 | Dhuhr 12:15 | Asr 15:30 | Maghrib 18:05 | Isha 19:25", 201, "🕌 حان وقت الصلاة", "حيّ على الصلاة.. استعد للوقوف بين يدي الله."));
        scheduleCard.addView(createScheduleItemRow("🍽️ مواعيد الوجبات الصحية", "الإفطار 08:00 ص | الغداء 02:00 م | العشاء 08:30 م", 202, "🍽️ وقت الوجبة الصحية", "تغذية جسمك بانتظام تحافظ على نشاطك وتركيزك."));
        scheduleCard.addView(createScheduleItemRow("😴 موعد النوم والاستعداد له", "تذكير النوم المبكر (10:30 م) مع جلسة تنفس", 203, "😴 حان وقت النوم", "أغلق الشاشات، خذ نفساً عميقاً، ونم مبكراً لصحة أفضل."));
        scheduleCard.addView(createScheduleItemRow("📿 تذكير الصلاة على النبي ﷺ", "تذكير دوري كل ساعتين بالصلاة على الحبيب ﷺ", 204, "📿 صلِّ على الحبيب ﷺ", "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ وعلى آله وصحبه أجمعين."));

        root.addView(scheduleCard);

        scrollView.addView(root);
        setContentView(scrollView);
    }

    private LinearLayout createScheduleItemRow(String title, String sub, int reqCode, String notifTitle, String notifBody) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(20, 18, 20, 18);
        GradientDrawable rowBg = new GradientDrawable();
        rowBg.setColor(Color.parseColor("#0F172A"));
        rowBg.setCornerRadius(18f);
        row.setBackground(rowBg);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 8, 0, 8);
        row.setLayoutParams(params);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvT = new TextView(this);
        tvT.setText(title);
        tvT.setTextColor(Color.parseColor("#F8FAFC"));
        tvT.setTextSize(15);
        tvT.setTypeface(null, Typeface.BOLD);

        TextView tvS = new TextView(this);
        tvS.setText(sub);
        tvS.setTextColor(Color.parseColor("#94A3B8"));
        tvS.setTextSize(12);
        tvS.setPadding(0, 4, 0, 0);

        textCol.addView(tvT);
        textCol.addView(tvS);

        TextView btnSetTime = new TextView(this);
        btnSetTime.setText("ضبط ⏰");
        btnSetTime.setTextColor(Color.parseColor("#38BDF8"));
        btnSetTime.setTextSize(13);
        btnSetTime.setTypeface(null, Typeface.BOLD);
        btnSetTime.setPadding(18, 12, 18, 12);
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(Color.parseColor("#1E293B"));
        btnBg.setCornerRadius(14f);
        btnSetTime.setBackground(btnBg);

        btnSetTime.setOnClickListener(v -> {
            Calendar now = Calendar.getInstance();
            new TimePickerDialog(this, (view, hourOfDay, minute) -> {
                scheduleExactNotification(reqCode, hourOfDay, minute, notifTitle, notifBody);
                String formatted = String.format(Locale.US, "%02d:%02d", hourOfDay, minute);
                tvS.setText("موعد التنبيه المفعّل يومياً: " + formatted);
                Toast.makeText(this, "تم ضبط التنبيه على الساعة " + formatted + " ✓", Toast.LENGTH_SHORT).show();
            }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), false).show();
        });

        row.addView(textCol);
        row.addView(btnSetTime);
        return row;
    }

    private void toggleBreathingExercise() {
        if (isBreathing) {
            isBreathing = false;
            breathHandler.removeCallbacksAndMessages(null);
            if (breathAnimator != null) breathAnimator.cancel();
            tvBreathCircle.setScaleX(1f);
            tvBreathCircle.setScaleY(1f);
            tvBreathCircle.setText("ابدأ");
            tvBreathGuide.setText("تم إيقاف الجلسة. خذ راحتك ✨");
            btnStartBreath.setText("بدء جلسة التنفس (شهيق / زفير)");
        } else {
            isBreathing = true;
            btnStartBreath.setText("إيقاف الجلسة ⏹️");
            runBreathCycle();
        }
    }

    private void runBreathCycle() {
        if (!isBreathing) return;
        // 1. شهيق (4 ثوانٍ)
        tvBreathCircle.setText("شهيق 🌬️");
        tvBreathGuide.setText("اسحب النفس ببطء وعمق من أنفك (4 ثوانٍ)...");
        vibrateGentle(60);
        animateCircle(1.0f, 1.45f, 4000);

        breathHandler.postDelayed(() -> {
            if (!isBreathing) return;
            // 2. حبس النفس (4 ثوانٍ)
            tvBreathCircle.setText("اثبت ✨");
            tvBreathGuide.setText("احبس النفس بهدوء في صدرك (4 ثوانٍ)...");
            vibrateGentle(40);

            breathHandler.postDelayed(() -> {
                if (!isBreathing) return;
                // 3. زفير (6 ثوانٍ)
                tvBreathCircle.setText("زفير 🍃");
                tvBreathGuide.setText("أخرج النفس ببطء من فمك وأرخِ كتفيك (6 ثوانٍ)...");
                vibrateGentle(80);
                animateCircle(1.45f, 1.0f, 6000);

                breathHandler.postDelayed(this::runBreathCycle, 6000);
            }, 4000);
        }, 4000);
    }

    private void animateCircle(float from, float to, long duration) {
        if (breathAnimator != null) breathAnimator.cancel();
        PropertyValuesHolder scaleX = PropertyValuesHolder.ofFloat(View.SCALE_X, from, to);
        PropertyValuesHolder scaleY = PropertyValuesHolder.ofFloat(View.SCALE_Y, from, to);
        breathAnimator = ObjectAnimator.ofPropertyValuesHolder(tvBreathCircle, scaleX, scaleY);
        breathAnimator.setDuration(duration);
        breathAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        breathAnimator.start();
    }

    private void vibrateGentle(long ms) {
        Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (v != null && v.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                v.vibrate(ms);
            }
        }
    }

    private void triggerInstantTestNotification() {
        Intent intent = new Intent(this, ReminderReceiver.class);
        intent.putExtra("id", 999);
        intent.putExtra("title", "💧 تذكير الرفيق اليومي");
        intent.putExtra("message", "اشرب كوباً من الماء الآن، وصلِّ على النبي ﷺ: اللهم صلِّ وسلم على نبينا محمد.");
        sendBroadcast(intent);
    }

    private void scheduleDefaultDailyReminders() {
        scheduleExactNotification(301, 9, 0, "💧 وقت شرب الماء", "ابدأ صباحك بكوب ماء نقي لتنشيط جسمك وعقلك.");
        scheduleExactNotification(302, 14, 30, "🌬️ لحظة تنفس وهدوء", "خذ دقيقة واحدة للتنفس العميق وتجديد طاقتك.");
        scheduleExactNotification(303, 17, 0, "📿 صلِّ على الحبيب ﷺ", "أكثر من الصلاة على النبي ﷺ في يومك تفرّج همومك.");
        scheduleExactNotification(304, 22, 30, "😴 الاستعداد للنوم", "حان موعد راحة جسدك، أطفئ الشاشات واستعد للنوم المبكر.");
    }

    private void scheduleExactNotification(int reqCode, int hour, int minute, String title, String message) {
        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        Intent intent = new Intent(this, ReminderReceiver.class);
        intent.putExtra("id", reqCode);
        intent.putExtra("title", title);
        intent.putExtra("message", message);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                this, reqCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, hour);
        cal.set(Calendar.MINUTE, minute);
        cal.set(Calendar.SECOND, 0);
        if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }

        alarmManager.setRepeating(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), AlarmManager.INTERVAL_DAY, pendingIntent);
    }

    private void updateSilentButtonUI(TextView btn) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(50f);
        if (isSilentMode) {
            btn.setText("صامت 🔕");
            btn.setTextColor(Color.parseColor("#FCA5A5"));
            shape.setColor(Color.parseColor("#3F1D24"));
            shape.setStroke(2, Color.parseColor("#EF4444"));
        } else {
            btn.setText("رنين 🔔");
            btn.setTextColor(Color.parseColor("#6EE7B7"));
            shape.setColor(Color.parseColor("#132E25"));
            shape.setStroke(2, Color.parseColor("#10B981"));
        }
        btn.setBackground(shape);
    }

    private LinearLayout createModernCard(String bgColor, String strokeColor) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(32, 30, 32, 30);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Color.parseColor(bgColor));
        shape.setCornerRadius(28f);
        shape.setStroke(2, Color.parseColor(strokeColor));
        card.setBackground(shape);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, 26);
        card.setLayoutParams(params);
        return card;
    }

    private Button createActionButton(String text, String bgColor, String textColor) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(Color.parseColor(textColor));
        btn.setTextSize(14);
        btn.setAllCaps(false);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setPadding(20, 20, 20, 20);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Color.parseColor(bgColor));
        shape.setCornerRadius(20f);
        btn.setBackground(shape);
        return btn;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        isBreathing = false;
        breathHandler.removeCallbacksAndMessages(null);
    }
}
