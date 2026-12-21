class DetectionModel {
  final String disease;
  final double confidence;
  final double calibratedConfidence;
  final List<double> boundingBox;

  const DetectionModel({
    required this.disease,
    required this.confidence,
    required this.calibratedConfidence,
    required this.boundingBox,
  });

  factory DetectionModel.fromJson(Map<String, dynamic> json) => DetectionModel(
        disease: (json['disease'] ?? '') as String,
        confidence: (json['confidence'] as num?)?.toDouble() ?? 0.0,
        calibratedConfidence: (json['calibratedConfidence'] as num?)?.toDouble() ?? 0.0,
        boundingBox: (json['boundingBox'] as List?)
                ?.map((v) => (v as num).toDouble())
                .toList() ??
            const [],
      );
}

class DiagnosisModel {
  final String id;
  final String imageId;
  final String? parcelId;
  final String status;
  final String? primaryDisease;
  final double? calibratedConfidence;
  final bool calibrated;
  final List<DetectionModel> detections;
  final String? modelVersion;
  final String? abstentionReason;
  final String? errorMessage;
  final String? provisionalWarning;
  final int? inferenceTimeMs;
  final String? createdAt;

  const DiagnosisModel({
    required this.id,
    required this.imageId,
    this.parcelId,
    required this.status,
    this.primaryDisease,
    this.calibratedConfidence,
    required this.calibrated,
    required this.detections,
    this.modelVersion,
    this.abstentionReason,
    this.errorMessage,
    this.provisionalWarning,
    this.inferenceTimeMs,
    this.createdAt,
  });

  bool get isConfirmed => status == 'CONFIRMED';
  bool get isAbstained => status == 'ABSTAINED';
  bool get isPending => status == 'PENDING' || status == 'PROCESSING';

  factory DiagnosisModel.fromJson(Map<String, dynamic> json) => DiagnosisModel(
        id: json['id'].toString(),
        imageId: json['imageId'].toString(),
        parcelId: json['parcelId']?.toString(),
        status: (json['status'] ?? 'PENDING') as String,
        primaryDisease: json['primaryDisease']?.toString(),
        calibratedConfidence: (json['calibratedConfidence'] as num?)?.toDouble(),
        calibrated: (json['calibrated'] ?? false) as bool,
        detections: (json['detections'] as List?)
                ?.map((e) => DetectionModel.fromJson(e as Map<String, dynamic>))
                .toList() ??
            const [],
        modelVersion: json['modelVersion']?.toString(),
        abstentionReason: json['abstentionReason']?.toString(),
        errorMessage: json['errorMessage']?.toString(),
        provisionalWarning: json['provisionalWarning']?.toString(),
        inferenceTimeMs: (json['inferenceTimeMs'] as num?)?.toInt(),
        createdAt: json['createdAt']?.toString(),
      );
}
