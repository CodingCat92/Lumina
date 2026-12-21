package it.lumina.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import it.lumina.app.R
import it.lumina.domain.Preferences

val Arcane=Color(0xFF604588)
val Emerald=Color(0xFF23634F)
val Gold=Color(0xFFE7C785)
val Brass=Color(0xFFAB8752)
val Parchment=Color(0xFFF4EDDF)
val Night=Color(0xFF142229)
val LocalLuminaPreferences=staticCompositionLocalOf { Preferences() }
val Nunito=FontFamily(Font(R.font.nunito))
val Readable=FontFamily(Font(R.font.atkinson))
val Inscription=FontFamily(Font(R.font.cinzel))
@Composable fun LuminaTheme(preferences:Preferences,content:@Composable ()->Unit) {
    val colors=if(preferences.dark) darkColorScheme(
        primary=Color(0xFFE9CE94),onPrimary=Night,primaryContainer=Color(0xFF43394E),onPrimaryContainer=Parchment,
        secondary=Color(0xFF91D5BA),onSecondary=Night,secondaryContainer=Color(0xFF304B42),onSecondaryContainer=Parchment,
        tertiary=Color(0xFFD8B6EE),background=if(preferences.highContrast) Color.Black else Night,onBackground=Parchment,
        surface=if(preferences.highContrast) Color.Black else Color(0xFF1E3037),onSurface=Parchment,
        surfaceVariant=Color(0xFF314147),onSurfaceVariant=Color(0xFFD8D5CC),outline=Color(0xFFB7A58B),outlineVariant=Color(0xFF677174),
        surfaceContainer=Color(0xFF25363D),surfaceContainerHigh=Color(0xFF2C3B42),surfaceContainerHighest=Color(0xFF35464D),surfaceContainerLow=Color(0xFF1A2B31))
    else lightColorScheme(
        primary=if(preferences.highContrast) Color(0xFF352343) else Arcane,onPrimary=Color.White,primaryContainer=Color(0xFFE5D9EA),onPrimaryContainer=Color(0xFF30203E),
        secondary=Emerald,onSecondary=Color.White,secondaryContainer=Color(0xFFDCE6DD),onSecondaryContainer=Night,
        tertiary=Color(0xFF72501E),background=if(preferences.highContrast) Color.White else Color(0xFFE7E0D3),onBackground=Night,
        surface=if(preferences.highContrast) Color.White else Parchment,onSurface=Night,
        surfaceVariant=Color(0xFFE5DECE),onSurfaceVariant=Color(0xFF4F514C),outline=Color(0xFF716650),outlineVariant=Color(0xFFA59981),
        surfaceContainer=Color(0xFFF0E8D9),surfaceContainerLow=Color(0xFFF6F0E4),surfaceContainerHigh=Color(0xFFE8DFCF),surfaceContainerHighest=Color(0xFFE1D6C3))
    val base=Typography()
    val heading=if(preferences.readableFont) Readable else Inscription
    val body=if(preferences.readableFont) Readable else Nunito
    val typography=Typography(
        headlineLarge=base.headlineLarge.copy(fontFamily=heading,fontWeight=FontWeight.Bold,fontSize=30.sp,lineHeight=38.sp),
        headlineMedium=base.headlineMedium.copy(fontFamily=heading,fontWeight=FontWeight.Bold,fontSize=25.sp,lineHeight=34.sp),
        titleLarge=base.titleLarge.copy(fontFamily=heading,fontWeight=FontWeight.SemiBold,fontSize=20.sp,lineHeight=28.sp),
        titleMedium=base.titleMedium.copy(fontFamily=body,fontWeight=FontWeight.Bold),
        bodyLarge=base.bodyLarge.copy(fontFamily=body,lineHeight=27.sp),
        bodyMedium=base.bodyMedium.copy(fontFamily=body,lineHeight=23.sp),
        bodySmall=base.bodySmall.copy(fontFamily=body,lineHeight=20.sp),
        labelLarge=base.labelLarge.copy(fontFamily=body,fontWeight=FontWeight.Bold),
        labelMedium=base.labelMedium.copy(fontFamily=body,fontWeight=FontWeight.SemiBold),
        labelSmall=base.labelSmall.copy(fontFamily=body))
    val density=LocalDensity.current
    CompositionLocalProvider(LocalLuminaPreferences provides preferences,LocalDensity provides Density(density.density,density.fontScale*preferences.textScale)) {
        PaintedSurfaces(!preferences.focus && !preferences.highContrast && preferences.theatre.quality>0) {
            MaterialTheme(colorScheme=colors,typography=typography,shapes=Shapes(extraSmall=RoundedCornerShape(6.dp),small=RoundedCornerShape(8.dp),medium=RoundedCornerShape(12.dp),large=RoundedCornerShape(16.dp),extraLarge=RoundedCornerShape(20.dp)),content=content)
        }
    }
}
@Composable private fun panelBrush():Brush {
    val base=MaterialTheme.colorScheme.surface
    val prefs=LocalLuminaPreferences.current
    return Brush.verticalGradient(if(prefs.highContrast || prefs.focus) listOf(base,base) else listOf(base,lerp(base,if(prefs.dark) Color.Black else Brass,.065f)))
}
@Composable fun LuminaCard(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit) {
    val brush=panelBrush()
    Surface(modifier,shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant),shadowElevation=if(LocalLuminaPreferences.current.highContrast) 0.dp else 3.dp) {
        Column(Modifier.background(brush).bookGrain().padding(22.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
    }
}
@Composable fun FramedCard(onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,content:@Composable ColumnScope.()->Unit) {
    val brush=panelBrush(); val sound=LocalLuminaAudio.current
    Surface(onClick={ sound?.event(it.lumina.domain.SoundEvent.SELECT); onClick() },modifier=modifier,enabled=enabled,shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant),shadowElevation=2.dp) {
        Column(Modifier.background(brush).bookGrain(),content=content)
    }
}
@Composable fun FramedCard(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit) {
    Surface(modifier,shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)) { Column(Modifier.background(panelBrush()).bookGrain(),content=content) }
}
/** Brass edge and light falloff are visual only: native button focus, ripple and semantics remain. */
@Composable fun MetalButton(onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,content:@Composable RowScope.()->Unit) {
    val prefs=LocalLuminaPreferences.current
    val sound=LocalLuminaAudio.current
    val base=MaterialTheme.colorScheme.primary
    val brush=Brush.verticalGradient(if(prefs.highContrast || prefs.focus) listOf(base,base) else listOf(lerp(base,Color.White,.12f),base,lerp(base,Color.Black,.14f)))
    val press=remember { MutableInteractionSource() }
    val down by press.collectIsPressedAsState()
    val scale by animateFloatAsState(if(down && prefs.animate) .968f else 1f,label="Pressione")
    Button(interactionSource=press,onClick={ sound?.event(it.lumina.domain.SoundEvent.SELECT); onClick() },modifier=modifier.graphicsLayer { scaleX=scale;scaleY=scale }.heightIn(min=48.dp).clip(MaterialTheme.shapes.small).then(if(enabled) Modifier.background(brush).bookGrain(action=true) else Modifier),enabled=enabled,shape=MaterialTheme.shapes.small,
        border=BorderStroke(1.dp,if(enabled) Brass else MaterialTheme.colorScheme.outlineVariant),colors=ButtonDefaults.buttonColors(containerColor=Color.Transparent),contentPadding=PaddingValues(horizontal=18.dp,vertical=12.dp),content=content)
}
@Composable fun PrimaryButton(label:String,onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true) {
    MetalButton(onClick,modifier.fillMaxWidth().heightIn(min=54.dp),enabled) { Text(label) }
}
@Composable fun SectionTitle(title:String,subtitle:String?=null,subtitleColor:Color=MaterialTheme.colorScheme.onSurfaceVariant) {
    Column(verticalArrangement=Arrangement.spacedBy(7.dp)) {
        if(!LocalLuminaPreferences.current.focus) HorizontalDivider(Modifier.width(42.dp),2.dp,Brass)
        Text(title,style=MaterialTheme.typography.headlineMedium)
        subtitle?.let { Text(it,style=MaterialTheme.typography.bodyMedium,color=subtitleColor) }
    }
}
@Composable fun CinematicIcon(imageVector:ImageVector,contentDescription:String?,modifier:Modifier=Modifier,tint:Color=LocalContentColor.current) {
    val prefs=LocalLuminaPreferences.current
    val index=when(imageVector.name.substringAfterLast('.')) {
        "Explore","Route"->0; "Map"->1; "AutoAwesome","AccountCircle"->2
        "Psychology","Timer"->3; "MenuBook","AutoStories"->4; "WorkspacePremium","Star"->5
        "Notes"->6; "Insights","Park","Eco","Spa"->7; "AccessibilityNew","Settings"->8
        "Handyman"->9; "Diamond"->10; "Lock"->11; "Lightbulb"->12; "Search"->13
        else->null
    }
    if(index!=null && !prefs.focus && !prefs.highContrast) CinematicArt(ArtRegion(R.drawable.regalia,4,4,index),modifier.size(31.dp),contentDescription,fit=true,placeholder=Color.Transparent)
    else Icon(imageVector,contentDescription,modifier,tint)
}
@Composable fun AppBackdrop(content:@Composable BoxScope.()->Unit) {
    val prefs=LocalLuminaPreferences.current
    val sound=LocalLuminaAudio.current
    val base=MaterialTheme.colorScheme.background
    Surface(Modifier.fillMaxSize(),color=base,contentColor=MaterialTheme.colorScheme.onBackground) {
        Box(Modifier.fillMaxSize().background(if(prefs.highContrast || prefs.focus) Brush.verticalGradient(listOf(base,base)) else Brush.verticalGradient(listOf(lerp(base,Brass,.06f),base,lerp(base,Night,.04f)))),content=content)
    }
}
