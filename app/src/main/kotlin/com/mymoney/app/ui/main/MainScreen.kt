package com.mymoney.app.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mymoney.app.BuildConfig
import com.mymoney.app.R
import com.mymoney.app.ui.theme.MyMoneyTheme

@Composable
fun MyMoneyScreen(modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier.fillMaxSize(),
    color = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .safeDrawingPadding()
        .padding(horizontal = 32.dp, vertical = 48.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = stringResource(R.string.app_name),
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.displaySmall,
      )
      Text(
        text = stringResource(R.string.tagline),
        modifier = Modifier.padding(top = 12.dp),
        color = MaterialTheme.colorScheme.onBackground,
        style = MaterialTheme.typography.titleMedium,
      )
      Text(
        text = stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
        modifier = Modifier.padding(top = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
      )
    }
  }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun MyMoneyScreenPreview() {
  MyMoneyTheme { MyMoneyScreen() }
}
