import 'dart:math' as math;

import 'package:fl_clash/models/models.dart';
import 'package:flutter_riverpod/legacy.dart';

/// Current speed and cumulative total, split into the part that went
/// through a proxy outbound and the part that went direct.
class SplitTraffic {
  const SplitTraffic({
    this.proxySpeed = const Traffic(),
    this.directSpeed = const Traffic(),
    this.proxyTotal = const Traffic(),
    this.directTotal = const Traffic(),
  });

  final Traffic proxySpeed;
  final Traffic directSpeed;
  final Traffic proxyTotal;
  final Traffic directTotal;
}

extension TrafficSplitExt on Traffic {
  /// This traffic minus [other], clamped at zero: the core rates the two
  /// counter sets on its own ticker, so a sample can briefly disagree.
  Traffic minusClamped(Traffic other) {
    return Traffic(
      up: math.max(0, up - other.up),
      down: math.max(0, down - other.down),
    );
  }
}

final splitTrafficProvider = StateProvider<SplitTraffic>(
  (ref) => const SplitTraffic(),
);
