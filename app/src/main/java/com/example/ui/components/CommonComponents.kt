package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CheckStatus
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.JetBrainsMonoFont

@Composable
fun TechBadge(
  text: String,
  containerColor: Color,
  contentColor: Color,
  modifier: Modifier = Modifier
) {
  Surface(
    color = containerColor,
    shape = RoundedCornerShape(6.dp),
    border = BorderStroke(1.dp, contentColor.copy(alpha = 0.25f)),
    modifier = modifier
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = JetBrainsMonoFont,
        fontWeight = FontWeight.SemiBold
      ),
      color = contentColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
    )
  }
}

@Composable
fun ScoreBadge(score: Int, modifier: Modifier = Modifier) {
  val (bg, fg) = when {
    score >= 80 -> EmeraldContainer to EmeraldAccent
    score >= 55 -> AmberContainer to AmberWarning
    else -> CoralContainer to CoralError
  }
  TechBadge(
    text = "$score/100",
    containerColor = bg,
    contentColor = fg,
    modifier = modifier
  )
}

@Composable
fun StatusDot(color: Color, label: String, modifier: Modifier = Modifier) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier = modifier
  ) {
    Box(
      modifier = Modifier
        .size(7.dp)
        .clip(CircleShape)
        .background(color)
    )
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
fun EntropyBar(entropy: Double, modifier: Modifier = Modifier) {
  val fraction = (entropy / 8.0).coerceIn(0.0, 1.0).toFloat()
  val barColor = when {
    entropy >= 7.2 -> CoralError
    entropy >= 6.0 -> AmberWarning
    else -> EmeraldAccent
  }
  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(6.dp)
      .clip(CircleShape)
      .background(MaterialTheme.colorScheme.surfaceContainerHighest)
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth(fraction)
        .height(6.dp)
        .clip(CircleShape)
        .background(barColor)
    )
  }
}

@Composable
fun CheckStatusRow(
  title: String,
  detail: String,
  status: CheckStatus,
  modifier: Modifier = Modifier
) {
  val (icon, tint, bg) = when (status) {
    CheckStatus.PASS -> Triple(Icons.Rounded.CheckCircle, EmeraldAccent, EmeraldContainer.copy(alpha = 0.45f))
    CheckStatus.WARN -> Triple(Icons.Rounded.WarningAmber, AmberWarning, AmberContainer.copy(alpha = 0.45f))
    CheckStatus.FAIL -> Triple(Icons.Rounded.ErrorOutline, CoralError, CoralContainer.copy(alpha = 0.45f))
  }
  Surface(
    color = bg,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, tint.copy(alpha = 0.25f)),
    modifier = modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.Top
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier
          .padding(top = 1.dp)
          .size(18.dp)
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(2.dp))
        Text(
          text = detail,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
  }
}

@Composable
fun EmptyStatePanel(
  icon: ImageVector,
  title: String,
  description: String,
  actionContent: @Composable (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(20.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    modifier = modifier.fillMaxWidth()
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp)
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(56.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(28.dp)
        )
      }
      Spacer(Modifier.height(14.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
      )
      if (actionContent != null) {
        Spacer(Modifier.height(16.dp))
        actionContent()
      }
    }
  }
}

@Composable
fun RuntimeInfoDialog(
  onDismiss: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    icon = {
      Icon(
        imageVector = Icons.Rounded.Info,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary
      )
    },
    title = {
      Text(
        text = stringResource(R.string.runtime_notice_title),
        style = MaterialTheme.typography.titleLarge
      )
    },
    text = {
      Text(
        text = stringResource(R.string.runtime_notice_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    },
    confirmButton = {
      Button(onClick = onDismiss) {
        Text(stringResource(R.string.action_close))
      }
    }
  )
}

@Composable
fun KeyValueRow(label: String, value: String, monoValue: Boolean = false) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 5.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Top
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.width(128.dp)
    )
    Text(
      text = value,
      style = if (monoValue) {
        MaterialTheme.typography.labelMedium
      } else {
        MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
      },
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.End,
      modifier = Modifier.weight(1f)
    )
  }
}
