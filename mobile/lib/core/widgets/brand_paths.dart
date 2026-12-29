import 'dart:math' as math;
import 'dart:typed_data';
import 'dart:ui';

/// SmartOlive brand geometry (generated from assets/logo.svg).
///
/// Everything is drawn as vectors, so the logo stays sharp at any size and
/// each part can be animated without image files or extra packages.
abstract final class BrandPaths {
  /// Drawing area of the symbol: x 14..262, y 1..249.
  static const Rect symbolBox = Rect.fromLTWH(14, 1, 248, 248);

  /// Drawing area of the wordmark.
  static const Size wordmarkBox = Size(756, 118);

  /// Where the small leaf is attached to the olive.
  static const Offset leafBase = Offset(152, 46);

  static const Offset _center = Offset(112, 150);
  static const double _tilt = 26 * math.pi / 180;

  static const Offset _cutTip = Offset(81.04, 136.24);
  static const Offset _cutMouth = Offset(232.4, 88.08);

  /// The olive body, before the two leaves are cut out of it.
  static final Path olive = (Path()
        ..addOval(Rect.fromCenter(center: Offset.zero, width: 151.36, height: 192.64)))
      .transform(_rotateAndMove(_tilt, _center));

  /// First leaf cut, opening to the upper right.
  static final Path _upperCut = Path()
    ..moveTo(_cutTip.dx, _cutTip.dy)
    ..arcToPoint(_cutMouth, radius: const Radius.circular(147.43))
    ..arcToPoint(_cutTip, radius: const Radius.circular(223.02))
    ..close();

  /// Second cut: the first one turned by 180 degrees around the olive.
  static final Path _lowerCut = _upperCut.transform(
    _rotateAndMove(math.pi, Offset(2 * _center.dx, 2 * _center.dy)),
  );

  /// The leaf on top of the olive.
  static final Path leaf = Path()
    ..moveTo(leafBase.dx, leafBase.dy)
    ..arcToPoint(const Offset(238, 14), radius: const Radius.circular(64.9))
    ..arcToPoint(leafBase, radius: const Radius.circular(87.5))
    ..close();

  static final Path _finished = _carve(1);

  /// The olive with both cuts opened by [t] (0 = plain olive, 1 = the "S").
  static Path carvedOlive(double t) {
    if (t <= 0.01) return olive;
    if (t >= 1) return _finished;
    return _carve(t);
  }

  static Path _carve(double t) {
    const mouth2 = Offset(224 - 232.4, 300 - 88.08);
    final upper = t >= 1 ? _upperCut : _upperCut.transform(_scaleAround(_cutMouth, t));
    final lower = t >= 1 ? _lowerCut : _lowerCut.transform(_scaleAround(mouth2, t));
    final first = Path.combine(PathOperation.difference, olive, upper);
    return Path.combine(PathOperation.difference, first, lower);
  }

  static final Path wordSmart = _parse(
    'M46.9 111.8Q38.7 111.8 31.9 109.8Q25.1 107.9 19.9 104.5Q14.7 101 11.3 96.7'
    'Q7.9 92.5 6.6 87.8L23.7 82.5Q25.6 88.1 31.3 92.3Q37 96.5 45.4 96.7Q55.2 96.7 60.9 92.6'
    'Q66.6 88.5 66.6 82Q66.6 76 61.8 72.1Q57 68.3 48.9 66.2L36 62.9Q28.6 61 22.7 57.2'
    'Q16.8 53.5 13.4 47.8Q10 42 10 34.2Q10 19.5 19.6 11.4Q29.2 3.2 47.1 3.2'
    'Q57.1 3.2 64.7 6.3Q72.3 9.4 77.2 14.7Q82.2 20 84.6 26.8L67.8 32.2Q65.5 26.2 60 22.3'
    'Q54.4 18.4 46.2 18.4Q37.6 18.4 32.8 22.4Q27.9 26.5 27.9 33.7Q27.9 39.5 31.7 42.7'
    'Q35.5 46 42.1 47.6L55 50.8Q69.1 54.2 76.9 62.6Q84.8 71 84.8 81.2Q84.8 90.2 80.4 97.1'
    'Q76 104 67.6 107.9Q59.1 111.8 46.9 111.8ZM99 110V35H114.8L115.5 45Q119 39.2 124.3 36.2'
    'Q129.8 33.2 136.7 33.2Q145.7 33.2 151.9 37.2Q158.2 41.3 161.1 49.6'
    'Q164.4 41.6 170.4 37.4Q176.4 33.2 184.5 33.2Q197.6 33.2 204.6 41.5'
    'Q211.6 49.9 211.5 67.1V110H194.8V71.6Q194.8 62.6 192.9 57.7Q190.9 52.9 187.6 50.9'
    'Q184.3 49 180 49Q172.2 48.8 167.9 54.5Q163.7 60.2 163.7 70.8V110H146.8V71.6'
    'Q146.8 62.6 145 57.7Q143.1 52.9 139.8 50.9Q136.5 49 132.2 49Q124.3 48.8 120.1 54.5'
    'Q115.8 60.2 115.8 70.8V110ZM250.9 111.8Q237.4 111.8 230 105.8Q222.6 99.8 222.6 88.8'
    'Q222.6 77.2 230.5 71Q238.3 64.8 252.4 64.8H271.5Q270.6 56.6 266.9 52.2'
    'Q263.1 47.9 255.8 47.9Q250.3 47.9 246.3 50.2Q242.2 52.4 239.4 57.2L224.7 51.8'
    'Q227.1 46.9 231.1 42.6Q235.1 38.3 241.1 35.8Q247.2 33.2 255.8 33.2Q266.7 33.2 274 37.5'
    'Q281.4 41.8 284.9 49.7Q288.4 57.6 288.4 68.9L288 110H272.6L272.1 100.8'
    'Q269.1 106.1 263.8 108.9Q258.4 111.8 250.9 111.8ZM253.1 97.7Q258.6 97.7 262.9 95.2'
    'Q267.1 92.8 269.5 88.5Q271.8 84.3 271.8 79.2V77.8H257.9Q247.8 77.8 243.8 80.5'
    'Q239.7 83.3 239.7 88.4Q239.7 92.8 243.2 95.2Q246.8 97.7 253.1 97.7ZM303.6 110V35H320.4'
    'V48.7Q324.9 41.6 332.1 38.2Q339.3 34.7 346.9 34.7V50.8Q340.1 50.8 334 52.6'
    'Q327.9 54.5 324.2 58.7Q320.4 62.9 320.4 69.8V110ZM386.1 111.8Q374.2 111.8 368 105.9'
    'Q361.8 100 361.8 88.8V49.4H349.3V35H361.8V11.6H378.4V35H398.7V49.4H378.4V85.7'
    'Q378.4 91 380.9 93.7Q383.4 96.3 388.2 96.3Q389.7 96.3 391.5 95.8Q393.3 95.2 395.6 93.5'
    'L401.7 106.2Q397.8 109 393.9 110.4Q390 111.8 386.1 111.8Z',
  );

  static final Path wordOlive = _parse(
    'M463.5 111.8Q447.6 111.8 435.4 104.8Q423.1 97.8 416.2 85.6Q409.3 73.4 409.3 57.6'
    'Q409.3 41.6 416.2 29.4Q423.1 17.2 435.2 10.3Q447.3 3.4 463 3.4Q478.9 3.4 491 10.3'
    'Q503.1 17.3 510 29.5Q516.9 41.8 516.9 57.6Q516.9 73.4 510.1 85.6'
    'Q503.2 97.8 491.2 104.8Q479.1 111.8 463.5 111.8ZM463.5 93Q473.1 93 480.4 88.5'
    'Q487.6 83.9 491.8 76Q495.9 68 495.9 57.6Q495.9 47.2 491.7 39.2Q487.5 31.2 480.1 26.7'
    'Q472.8 22.1 463 22.1Q453.6 22.1 446.2 26.7Q438.7 31.2 434.5 39.2Q430.3 47.2 430.3 57.6'
    'Q430.3 68 434.5 76Q438.7 83.9 446.2 88.5Q453.7 93 463.5 93ZM528.9 110V5H548.7V110Z'
    'M565.2 110V35H585V110ZM575.1 22.9Q570.6 22.9 567.1 19.5Q563.7 16.1 563.7 11.5'
    'Q563.7 6.8 567.1 3.4Q570.6 0 575.1 0Q579.7 0 583.1 3.4Q586.5 6.8 586.5 11.5'
    'Q586.5 16.1 583.1 19.5Q579.7 22.9 575.1 22.9ZM624.7 110 594 35H614.4L634.6 87.3'
    'L654.9 35H675.3L644.5 110ZM717 111.8Q705.9 111.8 697.3 106.8Q688.8 101.8 683.9 92.9'
    'Q679 84 679 72.5Q679 61 684.1 52.1Q689.1 43.2 697.9 38.2Q706.6 33.2 718 33.2'
    'Q727.9 33.2 736.3 38.4Q744.6 43.5 749.6 53.5Q754.6 63.5 754.6 77.8H699.8'
    'Q700.5 85.2 706.2 89.7Q711.9 94.1 719.1 94.1Q725.2 94.1 729.1 91.5Q733 88.8 735.1 84.7'
    'L752.8 91.5Q749.7 97.8 744.7 102.4Q739.6 107 732.8 109.4Q725.8 111.8 717 111.8Z'
    'M700.8 63.1H733.2Q732.8 58.4 730.2 55.5Q727.6 52.7 724.2 51.4Q720.8 50 717.4 50'
    'Q714.3 50 710.6 51.3Q706.9 52.6 704.2 55.4Q701.4 58.2 700.8 63.1Z',
  );

  static Float64List _rotateAndMove(double angle, Offset move) {
    final c = math.cos(angle);
    final s = math.sin(angle);
    return Float64List.fromList(
      [c, s, 0, 0, -s, c, 0, 0, 0, 0, 1, 0, move.dx, move.dy, 0, 1],
    );
  }

  static Float64List _scaleAround(Offset p, double k) => Float64List.fromList(
        [k, 0, 0, 0, 0, k, 0, 0, 0, 0, 1, 0, p.dx * (1 - k), p.dy * (1 - k), 0, 1],
      );

  /// Reads the small subset of SVG path commands used by the wordmark
  /// (absolute M, L, H, V, Q, C and Z).
  static Path _parse(String d) {
    final path = Path();
    var x = 0.0;
    var y = 0.0;
    for (final m in RegExp(r'([MLHVQCZ])([^MLHVQCZ]*)').allMatches(d)) {
      final n = RegExp(r'-?\d*\.?\d+')
          .allMatches(m.group(2)!)
          .map((e) => double.parse(e.group(0)!))
          .toList();
      switch (m.group(1)) {
        case 'M':
          x = n[0];
          y = n[1];
          path.moveTo(x, y);
          // Further points after a move are lines (SVG rule).
          for (var i = 2; i + 1 < n.length; i += 2) {
            x = n[i];
            y = n[i + 1];
            path.lineTo(x, y);
          }
        case 'L':
          for (var i = 0; i + 1 < n.length; i += 2) {
            x = n[i];
            y = n[i + 1];
            path.lineTo(x, y);
          }
        case 'H':
          x = n.last;
          path.lineTo(x, y);
        case 'V':
          y = n.last;
          path.lineTo(x, y);
        case 'Q':
          for (var i = 0; i + 3 < n.length; i += 4) {
            x = n[i + 2];
            y = n[i + 3];
            path.quadraticBezierTo(n[i], n[i + 1], x, y);
          }
        case 'C':
          for (var i = 0; i + 5 < n.length; i += 6) {
            x = n[i + 4];
            y = n[i + 5];
            path.cubicTo(n[i], n[i + 1], n[i + 2], n[i + 3], x, y);
          }
        case 'Z':
          path.close();
      }
    }
    return path;
  }
}
