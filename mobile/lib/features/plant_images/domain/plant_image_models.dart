class ParcelModel {
  final String id;
  final String ownerId;
  final String name;
  final String? region;
  final String? oliveVariety;
  final double? areaHectares;

  const ParcelModel({
    required this.id,
    required this.ownerId,
    required this.name,
    this.region,
    this.oliveVariety,
    this.areaHectares,
  });

  factory ParcelModel.fromJson(Map<String, dynamic> json) => ParcelModel(
        id: json['id'].toString(),
        ownerId: json['ownerId'].toString(),
        name: (json['name'] ?? '') as String,
        region: json['region']?.toString(),
        oliveVariety: json['oliveVariety']?.toString(),
        areaHectares: (json['areaHectares'] as num?)?.toDouble(),
      );
}

class PlantImageModel {
  final String id;
  final String parcelId;
  final String organType;
  final String qualityStatus;
  final double? qualityScore;
  final String? rejectionReason;
  final String? capturedAt;

  const PlantImageModel({
    required this.id,
    required this.parcelId,
    required this.organType,
    required this.qualityStatus,
    this.qualityScore,
    this.rejectionReason,
    this.capturedAt,
  });

  bool get isValid => qualityStatus == 'VALID';

  factory PlantImageModel.fromJson(Map<String, dynamic> json) => PlantImageModel(
        id: json['id'].toString(),
        parcelId: json['parcelId'].toString(),
        organType: (json['organType'] ?? 'LEAF') as String,
        qualityStatus: (json['qualityStatus'] ?? 'UNKNOWN') as String,
        qualityScore: (json['qualityScore'] as num?)?.toDouble(),
        rejectionReason: json['rejectionReason']?.toString(),
        capturedAt: json['capturedAt']?.toString(),
      );
}
