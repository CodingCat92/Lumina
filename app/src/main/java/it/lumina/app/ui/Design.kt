package it.lumina.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import it.lumina.app.R
import it.lumina.domain.*
import kotlin.math.*

val Arcane=Color(0xFF6954B8)
val Emerald=Color(0xFF24745E)
val Gold=Color(0xFFEAB84B)
val Parchment=Color(0xFFF8F1DF)
val Night=Color(0xFF252B43)
val LocalLuminaPreferences=staticCompositionLocalOf { Preferences() }
val Nunito=FontFamily(Font(R.font.nunito))
val Readable=FontFamily(Font(R.font.atkinson))
@Composable fun LuminaTheme(preferences:Preferences,content:@Composable ()->Unit) {
    val colors=if(preferences.dark) darkColorScheme(primary=Color(0xFFD1C2FF),secondary=Gold,background=Night,surface=Color(0xFF30364F),onSurface=Color.White)
    else lightColorScheme(primary=if(preferences.highContrast) Color(0xFF422575) else Arcane,secondary=Emerald,tertiary=Color(0xFF855D0E),background=Parchment,surface=Color(0xFFFFFCF4),onSurface=Night,onBackground=Night)
    val base=Typography()
    val typography=Typography(
        headlineLarge=base.headlineLarge.copy(fontFamily=Nunito,fontWeight=FontWeight.ExtraBold),
        headlineMedium=base.headlineMedium.copy(fontFamily=Nunito,fontWeight=FontWeight.ExtraBold),
        titleLarge=base.titleLarge.copy(fontFamily=Nunito,fontWeight=FontWeight.Bold),
        titleMedium=base.titleMedium.copy(fontFamily=Nunito,fontWeight=FontWeight.Bold),
        bodyLarge=base.bodyLarge.copy(fontFamily=if(preferences.readableFont) Readable else Nunito,lineHeight=27.sp),
        bodyMedium=base.bodyMedium.copy(fontFamily=Nunito),labelLarge=base.labelLarge.copy(fontFamily=Nunito,fontWeight=FontWeight.Bold)
    )
    val density=LocalDensity.current
    CompositionLocalProvider(LocalLuminaPreferences provides preferences, LocalDensity provides Density(density.density,density.fontScale*preferences.textScale)) {
        MaterialTheme(colorScheme=colors,typography=typography,shapes=Shapes(medium=RoundedCornerShape(20.dp),large=RoundedCornerShape(28.dp)),content=content)
    }
}
@Composable fun LuminaCard(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit) {
    Surface(modifier,shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surface,tonalElevation=1.dp) { Column(Modifier.padding(22.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content) }
}
@Composable fun PrimaryButton(label:String,onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true) {
    Box(modifier.padding(bottom=4.dp).clip(RoundedCornerShape(16.dp)).background(if(enabled) Color(0xFF46377E) else Color.Gray).padding(bottom=4.dp)) {
        Button(onClick,Modifier.heightIn(min=52.dp).fillMaxWidth(),enabled=enabled,shape=RoundedCornerShape(16.dp),contentPadding=PaddingValues(16.dp)) { Text(label) }
    }
}
@Composable fun SectionTitle(title:String,subtitle:String?=null) { Column(verticalArrangement=Arrangement.spacedBy(6.dp)) { Text(title,style=MaterialTheme.typography.headlineMedium); subtitle?.let { Text(it,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant) } } }

/** Original procedural vector artwork. Each creature has a distinct silhouette; no emoji assets. */
@Composable fun GuardianArt(guardian:Guardian,modifier:Modifier=Modifier,stage:Int=1) {
    val preferences=LocalLuminaPreferences.current
    val floatOffset=if(preferences.reducedMotion || preferences.focus) 0f else {
        val transition=rememberInfiniteTransition(label="Respiro del Custode")
        val floating by transition.animateFloat(0f,4f,infiniteRepeatable(tween(1900),RepeatMode.Reverse),label="Movimento delicato")
        floating
    }
    Canvas(modifier.semantics { contentDescription="${guardian.title}, ${guardian.creature}, stadio $stage" }) {
        val scale=min(size.width,size.height)/240f
        translate((size.width-240*scale)/2,(size.height-240*scale)/2-floatOffset*scale) { scale(scale) {
            drawCircle(Brush.radialGradient(listOf(Color(0xFFD9CFF3),Color(0x00D9CFF3)),center=Offset(120f,120f),radius=120f),116f,Offset(120f,120f))
            drawOval(Color(0x22352C65),Offset(55f,205f),Size(130f,18f))
            val main=when(guardian) { Guardian.FENN->Color(0xFFE8A257); Guardian.DRAKO->Color(0xFF8C77CD); Guardian.NYX->Color(0xFF606DA5); Guardian.MILO->Color(0xFF69A080); Guardian.NAMI->Color(0xFF70BACA) }
            fun polygon(points:List<Offset>,color:Color) { drawPath(Path().apply { moveTo(points[0].x,points[0].y); points.drop(1).forEach { lineTo(it.x,it.y) }; close() },color) }
            when(guardian) {
                Guardian.FENN -> {
                    drawPath(Path().apply { moveTo(143f,178f); cubicTo(225f,193f,220f,116f,202f,102f); cubicTo(190f,150f,150f,122f,143f,178f); close() },main)
                    polygon(listOf(Offset(202f,102f),Offset(210f,139f),Offset(191f,140f)),Parchment)
                    polygon(listOf(Offset(67f,92f),Offset(58f,28f),Offset(101f,65f)),main)
                    polygon(listOf(Offset(142f,67f),Offset(184f,28f),Offset(172f,96f)),main)
                    polygon(listOf(Offset(70f,70f),Offset(67f,43f),Offset(89f,66f)),Color(0xFF8C5F8F))
                    polygon(listOf(Offset(153f,67f),Offset(175f,43f),Offset(165f,79f)),Color(0xFF8C5F8F))
                }
                Guardian.DRAKO -> {
                    polygon(listOf(Offset(78f,167f),Offset(20f,108f),Offset(31f,173f),Offset(67f,192f)),main)
                    polygon(listOf(Offset(163f,167f),Offset(218f,108f),Offset(209f,173f),Offset(173f,192f)),main)
                    polygon(listOf(Offset(77f,83f),Offset(78f,32f),Offset(107f,68f)),Gold)
                    polygon(listOf(Offset(139f,68f),Offset(166f,32f),Offset(166f,90f)),Gold)
                }
                Guardian.NYX -> {
                    polygon(listOf(Offset(62f,98f),Offset(59f,42f),Offset(109f,66f)),main)
                    polygon(listOf(Offset(130f,66f),Offset(182f,42f),Offset(176f,100f)),main)
                    drawOval(main,Offset(40f,134f),Size(50f,65f)); drawOval(main,Offset(153f,134f),Size(50f,65f))
                }
                Guardian.MILO -> {
                    drawLine(Color(0xFF706446),Offset(100f,78f),Offset(81f,23f),9f,StrokeCap.Round)
                    drawLine(Color(0xFF706446),Offset(140f,78f),Offset(161f,23f),9f,StrokeCap.Round)
                    drawOval(Color(0xFF9DC77C),Offset(42f,20f),Size(45f,24f)); drawOval(Color(0xFF9DC77C),Offset(158f,16f),Size(45f,24f))
                }
                Guardian.NAMI -> {
                    drawPath(Path().apply { moveTo(80f,84f); cubicTo(72f,35f,155f,52f,132f,18f); cubicTo(187f,39f,169f,82f,168f,91f); close() },main)
                    drawCircle(Color(0xFFBBE9EA),9f,Offset(196f,71f)); drawCircle(Color(0xFFBBE9EA),5f,Offset(44f,106f))
                }
            }
            drawOval(main,Offset(70f,125f),Size(100f,88f))
            drawOval(main,Offset(59f,63f),Size(123f,108f))
            drawOval(Parchment,Offset(84f,148f),Size(72f,52f))
            if(guardian==Guardian.FENN) { polygon(listOf(Offset(62f,110f),Offset(120f,145f),Offset(177f,110f),Offset(145f,158f),Offset(95f,158f)),Parchment) }
            if(guardian==Guardian.NYX) { drawCircle(Parchment,28f,Offset(91f,110f)); drawCircle(Parchment,28f,Offset(149f,110f)) }
            drawOval(Night,Offset(83f,102f),Size(13f,20f)); drawOval(Night,Offset(145f,102f),Size(13f,20f))
            drawCircle(Color.White,3f,Offset(87f,107f)); drawCircle(Color.White,3f,Offset(149f,107f))
            polygon(listOf(Offset(113f,129f),Offset(127f,129f),Offset(120f,137f)),if(guardian==Guardian.NYX) Gold else Night)
            drawArc(Night,25f,130f,false,Offset(111f,133f),Size(18f,13f),style=Stroke(2.2f))
            drawCircle(Color(0x55C3637B),9f,Offset(78f,131f)); drawCircle(Color(0x55C3637B),9f,Offset(163f,131f))
            polygon(listOf(Offset(87f,155f),Offset(151f,155f),Offset(140f,174f),Offset(93f,169f)),Arcane)
            polygon(listOf(Offset(118f,160f),Offset(127f,173f),Offset(119f,186f),Offset(111f,173f)),Gold)
            if(stage>=2) drawArc(Gold,195f,150f,false,Offset(52f,45f),Size(136f,137f),style=Stroke(5f))
            if(stage>=3) polygon(listOf(Offset(94f,57f),Offset(92f,34f),Offset(108f,44f),Offset(120f,22f),Offset(132f,44f),Offset(148f,34f),Offset(146f,57f)),Gold)
        } }
    }
}
@Composable fun Landscape(modifier:Modifier=Modifier) {
    Canvas(modifier.semantics { contentDescription="Isole di Lumina, sentieri e cristalli luminosi" }) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF30365E),Color(0xFF8E7BAA))))
        repeat(30) { i -> drawCircle(Color(0xBBFFF5CE),if(i%3==0) 2.5f else 1.3f,Offset(size.width*((i*37%97)/100f),size.height*((i*17%59)/100f))) }
        drawCircle(Color(0xFFFFEDB1),26.dp.toPx(),Offset(size.width*.8f,size.height*.23f))
        val hills=listOf(Color(0xFF615D8E),Color(0xFF4D5679),Color(0xFF394B64))
        hills.forEachIndexed { i,c -> drawPath(Path().apply { moveTo(0f,size.height); lineTo(0f,size.height*(.65f+i*.08f)); cubicTo(size.width*.3f,size.height*(.1f+i*.2f),size.width*.65f,size.height*(1f-i*.1f),size.width,size.height*(.4f+i*.15f)); lineTo(size.width,size.height); close() },c) }
        drawPath(Path().apply { moveTo(size.width*.45f,size.height); cubicTo(size.width*.8f,size.height*.75f,size.width*.2f,size.height*.7f,size.width*.52f,size.height*.5f) },Color(0xFFA8B19C),style=Stroke(9.dp.toPx(),cap=StrokeCap.Round))
        repeat(5) { i -> val x=size.width*(.16f+i*.16f); val y=size.height*(.76f+(i%2)*.1f); drawPath(Path().apply { moveTo(x,y-25); lineTo(x+10,y); lineTo(x,y+15); lineTo(x-10,y); close() },if(i%2==0) Gold else Color(0xFF9CBFCA)) }
    }
}
