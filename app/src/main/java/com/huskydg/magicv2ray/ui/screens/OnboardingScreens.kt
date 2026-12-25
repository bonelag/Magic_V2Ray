package com.huskydg.magicv2ray.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huskydg.magicv2ray.R
import com.huskydg.magicv2ray.ui.theme.LocalMvColors

@Composable
fun TermsScreen(
    onAgree: () -> Unit,
    onDecline: () -> Unit,
    onReadFull: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.surface0)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(listOf(cs.primary.copy(alpha = 0.25f), ext.cyan.copy(alpha = 0.16f)))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Gavel, contentDescription = null, tint = cs.primary, modifier = Modifier.size(26.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.terms_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                shape = RoundedCornerShape(20.dp),
                color = ext.surface1,
                border = BorderStroke(1.dp, ext.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp)
                ) {
                    Text(
                        text = stringResource(R.string.terms_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                }
            }

            TextButton(
                onClick = onReadFull,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(stringResource(R.string.terms_read), color = cs.primary)
                Spacer(Modifier.size(6.dp))
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onDecline,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, ext.outlineVariant)
            ) {
                Text(stringResource(R.string.terms_decline), color = cs.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = onAgree,
                modifier = Modifier
                    .weight(1.4f)
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.terms_agree), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun WelcomeScreen(
    onChooseRoot: () -> Unit,
    onChooseVpn: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.surface0)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(cs.primary, ext.primaryDeep))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
            }
            Column {
                Text(
                    text = stringResource(R.string.welcome_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.welcome_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
            }
        }

        ModeOptionCard(
            title = stringResource(R.string.mode_root_title),
            accent = cs.primary,
            icon = Icons.Rounded.AdminPanelSettings,
            features = listOf(
                Triple(Icons.Rounded.Bolt, stringResource(R.string.feat_faster), cs.primary),
                Triple(Icons.Rounded.BatteryChargingFull, stringResource(R.string.feat_battery), ext.cyan),
                Triple(Icons.Rounded.WarningAmber, stringResource(R.string.feat_needs_root), ext.warning)
            ),
            onClick = onChooseRoot
        )

        ModeOptionCard(
            title = stringResource(R.string.mode_vpn_title),
            accent = ext.violet,
            icon = Icons.Rounded.VpnKey,
            features = listOf(
                Triple(Icons.Rounded.Devices, stringResource(R.string.feat_compatible), ext.cyan),
                Triple(Icons.Rounded.Shield, stringResource(R.string.feat_background), cs.primary),
                Triple(Icons.Rounded.Speed, stringResource(R.string.feat_slower), ext.warning)
            ),
            onClick = onChooseVpn
        )

        Text(
            text = stringResource(R.string.welcome_hint),
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
        )
    }
}

@Composable
private fun ModeOptionCard(
    title: String,
    accent: Color,
    icon: ImageVector,
    features: List<Triple<ImageVector, String, Color>>,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    MvCard(
        cornerRadius = 22.dp,
        tonalLevel = 1,
        accentBorder = accent.copy(alpha = 0.35f),
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.16f),
                contentColor = accent
            ) {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.padding(6.dp).size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = ext.outlineVariant)
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            features.forEach { (fIcon, fText, fTint) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(fIcon, contentDescription = null, tint = fTint, modifier = Modifier.size(18.dp))
                    Text(
                        text = fText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun SetupBusyScreen(msgRes: Int) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.surface0)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(cs.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(44.dp),
                    color = cs.primary,
                    strokeWidth = 3.5.dp
                )
            }
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface
            )
            Text(
                text = stringResource(msgRes),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun SetupErrorScreen(
    titleRes: Int,
    detail: String,
    offerNonRoot: Boolean,
    onRetry: () -> Unit,
    onUseNonRoot: () -> Unit,
    onExit: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.surface0)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(cs.errorContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = cs.error, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        MvCard(tonalLevel = 1, cornerRadius = 18.dp) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onRetry,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.retry), fontWeight = FontWeight.SemiBold)
        }
        if (offerNonRoot) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onUseNonRoot,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(stringResource(R.string.use_nonroot), fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onExit) {
            Text(stringResource(R.string.exit), color = cs.onSurfaceVariant)
        }
    }
}
