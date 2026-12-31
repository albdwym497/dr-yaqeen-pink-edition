package com.dryaqeen.app.presentation.guide

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dryaqeen.app.presentation.components.DrYaqeenLogo
import com.dryaqeen.app.presentation.theme.DeepRose
import com.dryaqeen.app.presentation.theme.DustyRose
import com.dryaqeen.app.presentation.theme.Pink3DBackdrop
import com.dryaqeen.app.presentation.theme.Pink3DButton
import com.dryaqeen.app.presentation.theme.Pink3DCard
import com.dryaqeen.app.presentation.theme.RoseGold
import com.dryaqeen.app.presentation.theme.RoseSuccess
import com.dryaqeen.app.presentation.theme.UltimateBadgePill

private data class GuideSection(
    val title: String,
    val body: String,
)

private val guideSections = listOf(
    GuideSection("1. الصفحة الرئيسية", "نقطة البداية لمتابعة يومك: تعرض التحية الشخصية، التاريخ والساعة، المحاضرة التالية، عدد المحاضرات المكتملة والمتبقية، آخر ملف ومادة، نسبة الإنجاز، واقتراح «شن بندرس اليوم يا أميرة؟»."),
    GuideSection("2. المكتبة الذكية", "استوردي ملفات PDF وWord (DOCX) وPowerPoint (PPTX) وTXT والصور من هاتفك (ملفاً واحداً أو عدة ملفات معاً)، ونظّميها داخل مواد ومجلدات مستقلة مع البحث المحلي والفرز والمفضلة، كما يمكنكِ فتح أي ملف من مدير الملفات باستخدام «د. يقين»."),
    GuideSection("3. قارئ المحاضرات", "يتيح عرض الصفحات والتكبير والتصغير والانتقال السريع وحفظ آخر موضع قراءة تلقائياً، مع 6 أوضاع دراسة (قراءة، تدوين، تركيز، تعلّم ذكي، مراجعة، عرض) ووضع ليلي طبي يحمي ألوان صور التشريح والأشعة."),
    GuideSection("4. التدوين بالقلم", "تدوين حر فوق المحاضرة بألوان وأقلام متعددة (قلم حبر، جاف، رصاص، تمييز شفاف، ممحاة مسار/جزئية، تراجع وإعادة، وتحويل للأشكال). دعم حساسية الضغط ورفض راحة اليد يعتمد فعلياً على إمكانات جهازك وقلمك."),
    GuideSection("5. الهوامش والملاحظات", "افتحي الهامش الجانبي القابل للتمدد (أبيض، مسطّر، منقّط) لكتابة الشروحات والمصطلحات والأسئلة وربطها برقم الصفحة والمادة، وتبقى جميع الملاحظات محفوظة محلياً داخل قاعدة بيانات Room."),
    GuideSection("6. التسجيل الصوتي", "ابدئي التسجيل الصوتي بعد منح صلاحية الميكروفون، وأوقفيه مؤقتاً أو استكمليه واحفظيه مرتبطاً بالمحاضرة؛ ترتبط ضربات القلم بالطابع الزمني للرجوع مباشرة إلى اللحظة المناسبة."),
    GuideSection("7. Yaqeen AI", "مساعد طبي تعليمي باللغة العربية مع حفظ المصطلحات الإنجليزية: يشرح الفقرات والمحاضرات والصور، ويلخّص الصفحات، وينشئ أسئلة MCQ وبطاقات مراجعة ومقارنات ومخططات نصية. مخرجاته تعليمية ولا تحل محل المراجع الطبية أو الطبيب."),
    GuideSection("8. المواد الدراسية", "كل مادة تملك مساحة مستقلة تماماً (المحاضرات، الشيتات، الملاحظات، الملخصات، التسجيلات، البطاقات، الاختبارات، ونسبة الإنجاز) حتى لا تختلط ملاحظات Anatomy مع Physiology أو غيرها."),
    GuideSection("9. الجدول الدراسي", "أنشئي جدولك الأسبوعي واليومي، وأضيفي مواعيد المحاضرات والامتحانات والأولويات، واستخدمي أداة «قسّمي منهجك» لتوزيع المواد على الأيام مع أوقات راحة مرنة وقابلة للتعديل."),
    GuideSection("10. التذكيرات", "فعّلي تذكيرات الدراسة والأذكار من الإعدادات بعد منح صلاحية الإشعارات، مع احترام ساعات الهدوء الليلية (23:00–06:00) وزرّي «تأجيل 10 د» و«تم الإنجاز» وإعادة الجدولة بعد إعادة تشغيل الجهاز عند دعم النظام."),
    GuideSection("11. مساحة الطمأنينة", "زاوية هادئة تجمع الآيات القرآنية موثّقة بالسورة ورقم الآية والأدعية والأذكار الصحيحة والرسائل التحفيزية اللطيفة، مع فصل واضح بين القرآن والحديث الثابت والدعاء العام."),
    GuideSection("12. التقدم والإنجاز", "تابعي نسبة إنجاز كل مادة، المحاضرات المكتملة وقيد الدراسة والمتبقية، وساعات الدراسة المسجلة، والبطاقات المستحقة دون ضغط نفسي — الهدف هو الاستمرارية الهادئة."),
    GuideSection("13. الحساب والمزامنة", "التطبيق يعمل Offline-First وتحفظ بياناتك محلياً أولاً. المزامنة السحابية عبر Firebase Auth وFirestore وStorage تتطلب ربط ملف google-services.json؛ ولذلك تعرض شاشة السحابة الحالة بصدق دون أي تسجيل دخول وهمي."),
    GuideSection("14. إعدادات Gemini", "افتحي الإعدادات ← Gemini Connection Center، تأكدي من وجود المفتاح في Android Keystore (موجود/مفقود)، واضغطي «تحديث قائمة النماذج الحية» ثم «اختبار الاتصال» (يرسل سؤال Mitochondria الحقيقي). لا تظهر حالة «متصل وموثق» إلا بعد استلام رد طبي فعلي من Gemini Developer API v1beta."),
)

private val quickStartSteps = listOf(
    "افتحي المكتبة واستوردي محاضراتك من الهاتف (أو اختاري «فتح باستخدام د. يقين» من مدير الملفات).",
    "أنشئي المواد التي تدرسينها أو عدّلي المواد الافتراضية بما يطابق جدولك الفعلي.",
    "انقلي كل محاضرة أو شيت إلى مادته الصحيحة حتى تبقى ملفاتك منظمة ومفصولة.",
    "افتحي المحاضرة من القارئ؛ سيحفظ التطبيق آخر صفحة تلقائياً للعودة إليها بضغطة واحدة.",
    "اكتبي ملاحظاتك بالقلم أو لوحة المفاتيح واستخدمي الهامش الجانبي للنقاط المهمة.",
    "استخدمي Yaqeen AI أو «أدوات الفهم والحفظ» عندما تحتاجين إلى شرح أو تلخيص أو استرجاع نشط.",
    "أضيفي المحاضرات والمراجعات ومواعيد الامتحانات إلى جدولك الدراسي.",
    "فعّلي التذكيرات المناسبة لكِ وتحكمي في ساعات الهدوء الليلية من الإعدادات.",
    "تابعي إنجازك الهادئ من لوحة التقدم والحلقة ثلاثية الأبعاد في الرئيسية.",
    "تحققي من حالة النسخ الاحتياطي المحلي JSON أو المزامنة السحابية من شاشة My Cloud.",
)

@Composable
fun YaqeenGuideScreen(
    onOpenLibrary: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    var activeTab by remember { mutableIntStateOf(0) }

    Pink3DBackdrop {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Pink3DCard(glassmorphic = true, elevationDp = 12.dp, accentColor = DeepRose) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DrYaqeenLogo(compact = true)
                            UltimateBadgePill("دليلكِ الخاص")
                        }
                        Text("دليلكِ إلى Dr. Yaqeen", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = activeTab == 0, onClick = { activeTab = 0 }, label = { Text("الرسالة والأقسام (14)") })
                            FilterChip(selected = activeTab == 1, onClick = { activeTab = 1 }, label = { Text("كيف أبدأ الاستخدام؟") })
                        }
                    }
                }
            }

            if (activeTab == 0) {
                item {
                    Pink3DCard(elevationDp = 10.dp, accentColor = RoseGold) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Favorite, contentDescription = null, tint = DeepRose, modifier = Modifier.size(20.dp))
                                Text("إلى يقين...", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = DeepRose)
                            }
                            Text(
                                text = "هذا التطبيق ليس مجرد مساحة لحفظ الملفات أو قراءة المحاضرات، بل مساحة صغيرة صُممت لترافقكِ في رحلتكِ العلمية، وتساعدكِ على ترتيب أفكاركِ ووقتكِ ومحاضراتكِ، وتجمع لكِ أدوات الدراسة في مكان واحد.\n\n" +
                                    "تم إعداد هذا التطبيق بكل حب، مع الحرص على أن تكون كل تفاصيله قريبة من احتياجاتكِ، وأن تجدي فيه ما يساعدكِ على الدراسة براحة وتنظيم وثقة.\n\n" +
                                    "نتمنى أن يكون رفيقاً جميلاً في أيام الدراسة، وذاكرة تحفظ اجتهادكِ، ومساحة تعودين إليها كلما احتجتِ إلى ترتيب يومكِ أو مراجعة معلومة أو استعادة حماسكِ.\n\n" +
                                    "نتمنى لكِ علماً نافعاً، وتوفيقاً دائماً، ومستقبلاً يليق بكل تعبكِ واجتهادكِ.\n\n" +
                                    "مع أطيب الأمنيات،\nفريق إعداد Dr. Yaqeen",
                                style = MaterialTheme.typography.bodyMedium,
                                lineHeight = MaterialTheme.typography.bodyMedium.lineHeight * 1.25f,
                            )
                        }
                    }
                }

                itemsIndexed(guideSections) { _, section ->
                    Pink3DCard(elevationDp = 5.dp, contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DeepRose)
                            Text(section.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                item {
                    Pink3DCard(elevationDp = 8.dp, accentColor = RoseSuccess) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = RoseSuccess)
                                Text("كيف أبدأ استخدام التطبيق؟", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                            Text("عشر خطوات بسيطة لتبدئي يومكِ الدراسي بثقة وتنظيم:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                itemsIndexed(quickStartSteps) { index, step ->
                    Pink3DCard(elevationDp = 4.dp, contentPadding = PaddingValues(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                color = DeepRose.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(34.dp),
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text("${index + 1}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DeepRose)
                                }
                            }
                            Text(step, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Pink3DButton(onClick = onOpenLibrary, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Text("ابدئي بالمكتبة")
                        }
                        Pink3DButton(onClick = onOpenSettings, containerColor = DustyRose, modifier = Modifier.weight(1f)) {
                            Text("إعداد Gemini")
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(10.dp)) }
        }
    }
}
