package com.example.ui.icons.automirrored.rounded

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

private var _backspace: ImageVector? = null

val Icons.AutoMirrored.Rounded.Backspace: ImageVector
  get() {
    if (_backspace != null) return _backspace!!
    _backspace = ImageVector.Builder(
      name = "AutoMirrored.Rounded.Backspace",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
      autoMirror = true,
    ).apply {
      path(
        fill = SolidColor(Color.Black),
        pathFillType = PathFillType.NonZero,
      ) {
        moveTo(22.0f, 3.0f)
        lineTo(7.0f, 3.0f)
        curveToRelative(-0.69f, 0f, -1.23f, 0.35f, -1.59f, 0.88f)
        lineTo(0.37f, 11.45f)
        curveToRelative(-0.22f, 0.34f, -0.22f, 0.77f, 0f, 1.11f)
        lineToRelative(5.04f, 7.56f)
        curveToRelative(0.36f, 0.52f, 0.9f, 0.88f, 1.59f, 0.88f)
        horizontalLineToRelative(15.0f)
        curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2.0f)
        lineTo(24.0f, 5.0f)
        curveToRelative(0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(18.3f, 16.3f)
        curveToRelative(-0.39f, 0.39f, -1.02f, 0.39f, -1.41f, 0f)
        lineTo(14.0f, 13.41f)
        lineToRelative(-2.89f, 2.89f)
        curveToRelative(-0.39f, 0.39f, -1.02f, 0.39f, -1.41f, 0f)
        curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0f, -1.41f)
        lineTo(12.59f, 12.0f)
        lineTo(9.7f, 9.11f)
        curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0f, -1.41f)
        curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0f)
        lineTo(14.0f, 10.59f)
        lineToRelative(2.89f, -2.89f)
        curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0f)
        curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0f, 1.41f)
        lineTo(15.41f, 12.0f)
        lineToRelative(2.89f, 2.89f)
        curveToRelative(0.38f, 0.38f, 0.38f, 1.02f, 0f, 1.41f)
        close()
      }
    }.build()
    return _backspace!!
  }

private var _openInNew: ImageVector? = null

val Icons.AutoMirrored.Rounded.OpenInNew: ImageVector
  get() {
    if (_openInNew != null) return _openInNew!!
    _openInNew = ImageVector.Builder(
      name = "AutoMirrored.Rounded.OpenInNew",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
      autoMirror = true,
    ).apply {
      path(
        fill = SolidColor(Color.Black),
        pathFillType = PathFillType.NonZero,
      ) {
        moveTo(18.0f, 19.0f)
        horizontalLineTo(6.0f)
        curveToRelative(-0.55f, 0f, -1.0f, -0.45f, -1.0f, -1.0f)
        verticalLineTo(6.0f)
        curveToRelative(0f, -0.55f, 0.45f, -1.0f, 1f, -1.0f)
        horizontalLineToRelative(5.0f)
        curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(5.0f)
        curveToRelative(-1.11f, 0f, -2.0f, 0.9f, -2.0f, 2f)
        verticalLineToRelative(14.0f)
        curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2.0f)
        verticalLineToRelative(-6.0f)
        curveToRelative(0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1f)
        verticalLineToRelative(5.0f)
        curveToRelative(0f, 0.55f, -0.45f, 1f, -1.0f, 1f)
        close()
        moveTo(14.0f, 4.0f)
        curveToRelative(0f, 0.55f, 0.45f, 1f, 1f, 1f)
        horizontalLineToRelative(2.59f)
        lineToRelative(-9.13f, 9.13f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0f, 1.41f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0f)
        lineTo(19.0f, 6.41f)
        verticalLineTo(9.0f)
        curveToRelative(0f, 0.55f, 0.45f, 1f, 1f, 1f)
        reflectiveCurveToRelative(1f, -0.45f, 1f, -1.0f)
        verticalLineTo(4.0f)
        curveToRelative(0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-5.0f)
        curveToRelative(-0.55f, 0f, -1.0f, 0.45f, -1.0f, 1f)
        close()
      }
    }.build()
    return _openInNew!!
  }

private var _playlistAdd: ImageVector? = null

val Icons.AutoMirrored.Rounded.PlaylistAdd: ImageVector
  get() {
    if (_playlistAdd != null) return _playlistAdd!!
    _playlistAdd = ImageVector.Builder(
      name = "AutoMirrored.Rounded.PlaylistAdd",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
      autoMirror = true,
    ).apply {
      path(
        fill = SolidColor(Color.Black),
        pathFillType = PathFillType.NonZero,
      ) {
        moveTo(13.0f, 10.0f)
        lineTo(3.0f, 10.0f)
        curveToRelative(-0.55f, 0f, -1.0f, 0.45f, -1.0f, 1f)
        reflectiveCurveToRelative(0.45f, 1f, 1f, 1f)
        horizontalLineToRelative(10.0f)
        curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        close()
        moveTo(13.0f, 6.0f)
        lineTo(3.0f, 6.0f)
        curveToRelative(-0.55f, 0f, -1.0f, 0.45f, -1.0f, 1f)
        reflectiveCurveToRelative(0.45f, 1f, 1f, 1f)
        horizontalLineToRelative(10.0f)
        curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        close()
        moveTo(18.0f, 14.0f)
        verticalLineToRelative(-3.0f)
        curveToRelative(0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1f)
        verticalLineToRelative(3.0f)
        horizontalLineToRelative(-3.0f)
        curveToRelative(-0.55f, 0f, -1.0f, 0.45f, -1.0f, 1f)
        reflectiveCurveToRelative(0.45f, 1f, 1f, 1f)
        horizontalLineToRelative(3.0f)
        verticalLineToRelative(3.0f)
        curveToRelative(0f, 0.55f, 0.45f, 1f, 1f, 1f)
        reflectiveCurveToRelative(1f, -0.45f, 1f, -1.0f)
        verticalLineToRelative(-3.0f)
        horizontalLineToRelative(3.0f)
        curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-3.0f)
        close()
        moveTo(3.0f, 16.0f)
        horizontalLineToRelative(6.0f)
        curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(3.0f, 14.0f)
        curveToRelative(-0.55f, 0f, -1.0f, 0.45f, -1.0f, 1f)
        reflectiveCurveToRelative(0.45f, 1f, 1f, 1f)
        close()
      }
    }.build()
    return _playlistAdd!!
  }

private var _redo: ImageVector? = null

val Icons.AutoMirrored.Rounded.Redo: ImageVector
  get() {
    if (_redo != null) return _redo!!
    _redo = ImageVector.Builder(
      name = "AutoMirrored.Rounded.Redo",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
      autoMirror = true,
    ).apply {
      path(
        fill = SolidColor(Color.Black),
        pathFillType = PathFillType.NonZero,
      ) {
        moveTo(18.4f, 10.6f)
        curveTo(16.55f, 8.99f, 14.15f, 8.0f, 11.5f, 8.0f)
        curveToRelative(-4.16f, 0f, -7.74f, 2.42f, -9.44f, 5.93f)
        curveToRelative(-0.32f, 0.67f, 0.04f, 1.47f, 0.75f, 1.71f)
        curveToRelative(0.59f, 0.2f, 1.23f, -0.08f, 1.5f, -0.64f)
        curveToRelative(1.3f, -2.66f, 4.03f, -4.5f, 7.19f, -4.5f)
        curveToRelative(1.95f, 0f, 3.73f, 0.72f, 5.12f, 1.88f)
        lineToRelative(-1.91f, 1.91f)
        curveToRelative(-0.63f, 0.63f, -0.19f, 1.71f, 0.7f, 1.71f)
        horizontalLineTo(21.0f)
        curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1.0f)
        verticalLineTo(9.41f)
        curveToRelative(0f, -0.89f, -1.08f, -1.34f, -1.71f, -0.71f)
        lineToRelative(-1.89f, 1.9f)
        close()
      }
    }.build()
    return _redo!!
  }

private var _sort: ImageVector? = null

val Icons.AutoMirrored.Rounded.Sort: ImageVector
  get() {
    if (_sort != null) return _sort!!
    _sort = ImageVector.Builder(
      name = "AutoMirrored.Rounded.Sort",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
      autoMirror = true,
    ).apply {
      path(
        fill = SolidColor(Color.Black),
        pathFillType = PathFillType.NonZero,
      ) {
        moveTo(4.0f, 18.0f)
        horizontalLineToRelative(4.0f)
        curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(4.0f, 16.0f)
        curveToRelative(-0.55f, 0f, -1.0f, 0.45f, -1.0f, 1f)
        reflectiveCurveToRelative(0.45f, 1f, 1f, 1f)
        close()
        moveTo(3.0f, 7.0f)
        curveToRelative(0f, 0.55f, 0.45f, 1f, 1f, 1f)
        horizontalLineToRelative(16.0f)
        curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(4.0f, 6.0f)
        curveToRelative(-0.55f, 0f, -1.0f, 0.45f, -1.0f, 1f)
        close()
        moveTo(4.0f, 13.0f)
        horizontalLineToRelative(10.0f)
        curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(4.0f, 11.0f)
        curveToRelative(-0.55f, 0f, -1.0f, 0.45f, -1.0f, 1f)
        reflectiveCurveToRelative(0.45f, 1f, 1f, 1f)
        close()
      }
    }.build()
    return _sort!!
  }

private var _undo: ImageVector? = null

val Icons.AutoMirrored.Rounded.Undo: ImageVector
  get() {
    if (_undo != null) return _undo!!
    _undo = ImageVector.Builder(
      name = "AutoMirrored.Rounded.Undo",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
      autoMirror = true,
    ).apply {
      path(
        fill = SolidColor(Color.Black),
        pathFillType = PathFillType.NonZero,
      ) {
        moveTo(12.5f, 8.0f)
        curveToRelative(-2.65f, 0f, -5.05f, 0.99f, -6.9f, 2.6f)
        lineTo(3.71f, 8.71f)
        curveTo(3.08f, 8.08f, 2f, 8.52f, 2f, 9.41f)
        verticalLineTo(15.0f)
        curveToRelative(0f, 0.55f, 0.45f, 1f, 1f, 1f)
        horizontalLineToRelative(5.59f)
        curveToRelative(0.89f, 0f, 1.34f, -1.08f, 0.71f, -1.71f)
        lineToRelative(-1.91f, -1.91f)
        curveToRelative(1.39f, -1.16f, 3.16f, -1.88f, 5.12f, -1.88f)
        curveToRelative(3.16f, 0f, 5.89f, 1.84f, 7.19f, 4.5f)
        curveToRelative(0.27f, 0.56f, 0.91f, 0.84f, 1.5f, 0.64f)
        curveToRelative(0.71f, -0.23f, 1.07f, -1.04f, 0.75f, -1.72f)
        curveTo(20.23f, 10.42f, 16.65f, 8.0f, 12.5f, 8.0f)
        close()
      }
    }.build()
    return _undo!!
  }

