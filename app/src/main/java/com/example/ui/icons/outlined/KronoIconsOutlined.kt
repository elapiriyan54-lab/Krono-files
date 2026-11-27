package com.example.ui.icons.outlined

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

private var _folder: ImageVector? = null

val Icons.Outlined.Folder: ImageVector
  get() {
    if (_folder != null) return _folder!!
    _folder = ImageVector.Builder(
      name = "Outlined.Folder",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply {
      path(
        fill = SolidColor(Color.Black),
        pathFillType = PathFillType.NonZero,
      ) {
        moveTo(9.17f, 6.0f)
        lineToRelative(2f, 2f)
        horizontalLineTo(20.0f)
        verticalLineToRelative(10.0f)
        horizontalLineTo(4.0f)
        verticalLineTo(6.0f)
        horizontalLineToRelative(5.17f)
        moveTo(10.0f, 4.0f)
        horizontalLineTo(4.0f)
        curveToRelative(-1.1f, 0f, -1.99f, 0.9f, -1.99f, 2f)
        lineTo(2f, 18.0f)
        curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
        horizontalLineToRelative(16.0f)
        curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2.0f)
        verticalLineTo(8.0f)
        curveToRelative(0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        horizontalLineToRelative(-8.0f)
        lineToRelative(-2.0f, -2.0f)
        close()
      }
    }.build()
    return _folder!!
  }

