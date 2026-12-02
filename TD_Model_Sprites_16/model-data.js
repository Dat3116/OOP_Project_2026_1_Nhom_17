const paintedPack = {
  "format": "thu-thanh-directional-v1",
  "directions": 16,
  "stepDegrees": 22.5,
  "columns": 4,
  "rows": 4,
  "cell": 256,
  "anchorX": 128,
  "anchorY": 174,
  "zeroDegrees": "right",
  "positiveDirection": "clockwise",
  "sprites": {
    "barracks": {
      "name": "Trại lính",
      "file": "models/barracks.png",
      "scale": 0.4635,
      "reference": "art/barracks-fixed.png",
      "frameCount": 1
    },
    "machine-gun": {
      "name": "Trung liên",
      "file": "models/machine-gun.png",
      "scale": 0.33,
      "reference": "art/machine-gun.png"
    },
    "mortar": {
      "name": "Cối 82",
      "file": "models/mortar.png",
      "scale": 0.37,
      "reference": "art/mortar.png",
      "muzzles": [
        [
          36.156,
          -98.326
        ],
        [
          29.068,
          -86.285
        ],
        [
          17.666,
          -80.66
        ],
        [
          8.17,
          -78.602
        ],
        [
          0,
          -78.078
        ],
        [
          -8.17,
          -78.602
        ],
        [
          -17.666,
          -80.66
        ],
        [
          -29.068,
          -86.285
        ],
        [
          -36.156,
          -98.326
        ],
        [
          -29.068,
          -110.366
        ],
        [
          -17.666,
          -115.991
        ],
        [
          -8.17,
          -118.049
        ],
        [
          0,
          -118.573
        ],
        [
          8.17,
          -118.049
        ],
        [
          17.666,
          -115.991
        ],
        [
          29.068,
          -110.366
        ]
      ],
      "frameCount": 16,
      "model3d": "models-3d/mortar.glb",
      "crew": [
        {
          "role": "Người giữ ống",
          "local": [
            -12.2,
            10.5,
            0
          ],
          "localFacingRadians": -0.55,
          "head": [
            [
              -25.954,
              -43.839
            ],
            [
              -35.286,
              -55.144
            ],
            [
              -33.838,
              -63.464
            ],
            [
              -29.486,
              -68.508
            ],
            [
              -24.248,
              -71.952
            ],
            [
              -17.756,
              -74.644
            ],
            [
              -8.475,
              -76.734
            ],
            [
              6.447,
              -76.978
            ],
            [
              25.954,
              -70.997
            ],
            [
              35.286,
              -59.691
            ],
            [
              33.838,
              -51.371
            ],
            [
              29.486,
              -46.327
            ],
            [
              24.248,
              -42.883
            ],
            [
              17.756,
              -40.191
            ],
            [
              8.475,
              -38.101
            ],
            [
              -6.447,
              -37.857
            ]
          ]
        },
        {
          "role": "Người nạp",
          "local": [
            -8,
            -14.8,
            0
          ],
          "localFacingRadians": 0.8,
          "head": [
            [
              -18.234,
              -78.075
            ],
            [
              7.277,
              -80.098
            ],
            [
              23.276,
              -76.42
            ],
            [
              31.814,
              -72.032
            ],
            [
              36.888,
              -67.629
            ],
            [
              40.054,
              -62.697
            ],
            [
              41.094,
              -56.234
            ],
            [
              36.596,
              -46.882
            ],
            [
              18.234,
              -36.76
            ],
            [
              -7.277,
              -34.737
            ],
            [
              -23.276,
              -38.415
            ],
            [
              -31.814,
              -42.803
            ],
            [
              -36.888,
              -47.206
            ],
            [
              -40.054,
              -52.138
            ],
            [
              -41.094,
              -58.602
            ],
            [
              -36.596,
              -67.953
            ]
          ]
        }
      ]
    },
    "artillery": {
      "name": "Pháo 105",
      "file": "models/artillery.png",
      "scale": 0.45,
      "reference": "art/artillery.png",
      "muzzles": [
        [
          107.562,
          -83.46
        ],
        [
          86.477,
          -47.64
        ],
        [
          52.555,
          -30.905
        ],
        [
          24.305,
          -24.783
        ],
        [
          0,
          -23.225
        ],
        [
          -24.305,
          -24.783
        ],
        [
          -52.555,
          -30.905
        ],
        [
          -86.477,
          -47.64
        ],
        [
          -107.562,
          -83.46
        ],
        [
          -86.477,
          -119.28
        ],
        [
          -52.555,
          -136.015
        ],
        [
          -24.305,
          -142.137
        ],
        [
          0,
          -143.695
        ],
        [
          24.305,
          -142.137
        ],
        [
          52.555,
          -136.015
        ],
        [
          86.477,
          -119.28
        ]
      ],
      "frameCount": 16,
      "model3d": "models-3d/artillery.glb",
      "crew": [
        {
          "role": "Người chỉnh hướng",
          "local": [
            -19.4,
            18.25,
            0
          ],
          "localFacingRadians": -0.54,
          "head": [
            [
              -45.282,
              -31.471
            ],
            [
              -63.295,
              -51.514
            ],
            [
              -61.578,
              -66.546
            ],
            [
              -54.281,
              -75.773
            ],
            [
              -45.219,
              -82.151
            ],
            [
              -33.817,
              -87.217
            ],
            [
              -17.329,
              -91.291
            ],
            [
              9.515,
              -92.231
            ],
            [
              45.282,
              -82.116
            ],
            [
              63.295,
              -62.072
            ],
            [
              61.578,
              -47.041
            ],
            [
              54.281,
              -37.813
            ],
            [
              45.219,
              -31.436
            ],
            [
              33.817,
              -26.37
            ],
            [
              17.329,
              -22.296
            ],
            [
              -9.515,
              -21.355
            ]
          ]
        },
        {
          "role": "Người ở khóa nòng",
          "local": [
            -23.9,
            -14.85,
            0
          ],
          "localFacingRadians": 0.44,
          "head": [
            [
              -60.307,
              -78.194
            ],
            [
              -25.76,
              -94.082
            ],
            [
              3.876,
              -96.716
            ],
            [
              23.599,
              -94.528
            ],
            [
              38.215,
              -90.565
            ],
            [
              50.854,
              -84.856
            ],
            [
              62.809,
              -75.803
            ],
            [
              71.21,
              -59.671
            ],
            [
              60.307,
              -35.393
            ],
            [
              25.76,
              -19.505
            ],
            [
              -3.876,
              -16.871
            ],
            [
              -23.599,
              -19.059
            ],
            [
              -38.215,
              -23.021
            ],
            [
              -50.854,
              -28.731
            ],
            [
              -62.809,
              -37.783
            ],
            [
              -71.21,
              -53.915
            ]
          ]
        }
      ]
    },
    "radar": {
      "name": "Radar phòng không",
      "file": "models/radar.png",
      "scale": 0.43,
      "reference": "art/radar.png",
      "muzzles": [
        [
          81.844,
          -76.947
        ],
        [
          47.934,
          -52.989
        ],
        [
          13.776,
          -45.561
        ],
        [
          -10.773,
          -45.322
        ],
        [
          -30.044,
          -47.939
        ],
        [
          -47.76,
          -52.926
        ],
        [
          -66.203,
          -62.003
        ],
        [
          -83.666,
          -80.042
        ],
        [
          -81.844,
          -110.596
        ],
        [
          -47.934,
          -134.553
        ],
        [
          -13.776,
          -141.981
        ],
        [
          10.773,
          -142.22
        ],
        [
          30.044,
          -139.604
        ],
        [
          47.76,
          -134.617
        ],
        [
          66.203,
          -125.54
        ],
        [
          83.666,
          -107.5
        ]
      ],
      "frameCount": 16,
      "model3d": "models-3d/radar.glb",
      "crew": [
        {
          "role": "Điều khiển radar",
          "local": [
            -6,
            9.15,
            15.5
          ],
          "localFacingRadians": -0.11,
          "head": [
            [
              -11.215,
              -55.211
            ],
            [
              -22.825,
              -61.495
            ],
            [
              -25.74,
              -67.341
            ],
            [
              -25.154,
              -71.395
            ],
            [
              -23.221,
              -74.495
            ],
            [
              -20.086,
              -77.271
            ],
            [
              -14.781,
              -80.048
            ],
            [
              -4.792,
              -82.404
            ],
            [
              11.215,
              -81.219
            ],
            [
              22.825,
              -74.935
            ],
            [
              25.74,
              -69.089
            ],
            [
              25.154,
              -65.035
            ],
            [
              23.221,
              -61.934
            ],
            [
              20.086,
              -59.159
            ],
            [
              14.781,
              -56.381
            ],
            [
              4.792,
              -54.025
            ]
          ]
        }
      ]
    },
    "tank": {
      "name": "Xe tăng",
      "file": "models/tank.png",
      "scale": 0.5517,
      "reference": "art/tank.png"
    },
    "jeep": {
      "name": "Xe gắn trung liên",
      "file": "models/jeep.png",
      "scale": 0.4138,
      "reference": "art/jeep.png"
    },
    "aircraft": {
      "name": "Máy bay",
      "file": "models/aircraft.png",
      "scale": 0.7284,
      "reference": "art/aircraft.png"
    },
    "infantry": {
      "name": "Bộ binh địch",
      "file": "models/infantry.png",
      "scale": 0.2275,
      "reference": "art/infantry.png"
    },
    "scout": {
      "name": "Trinh sát",
      "file": "models/scout.png",
      "scale": 0.21,
      "reference": "art/scout.png"
    },
    "elite": {
      "name": "Lính tinh nhuệ",
      "file": "models/elite.png",
      "scale": 0.2392,
      "reference": "art/elite.png"
    },
    "defender": {
      "name": "Lính chiến hào",
      "file": "models/defender.png",
      "scale": 0.2158,
      "reference": "art/defender.png"
    },
    "tank-hull": {
      "name": "Thân xe tăng",
      "file": "models/tank-hull.png",
      "scale": 0.5074,
      "mounts": [
        [
          -4.5822,
          -74.539
        ],
        [
          -12.2559,
          -86.958
        ],
        [
          -16.5497,
          -90.6851
        ],
        [
          -10.6878,
          -88.6928
        ],
        [
          -2.1781,
          -86.6771
        ],
        [
          14.0557,
          -92.6908
        ],
        [
          18.2936,
          -94.2
        ],
        [
          8.5137,
          -87.4669
        ],
        [
          1.834,
          -76.2126
        ],
        [
          1.7212,
          -84.014
        ],
        [
          -11.3352,
          -85.3883
        ],
        [
          -7.7023,
          -86.2176
        ],
        [
          -0.4091,
          -84.4483
        ],
        [
          15.0914,
          -91.1412
        ],
        [
          11.9863,
          -91.6812
        ],
        [
          4.0347,
          -87.5239
        ]
      ]
    },
    "tank-turret": {
      "name": "Khoang pháo xe tăng",
      "file": "models/tank-turret.png",
      "scale": 0.4103,
      "muzzles": [
        [
          113.3074,
          -27.0393
        ],
        [
          94.2939,
          0
        ],
        [
          72.1047,
          16.7386
        ],
        [
          23.2506,
          33.4772
        ],
        [
          1.2876,
          28.4174
        ],
        [
          -42.626,
          25.834
        ],
        [
          -79.8302,
          12.917
        ],
        [
          -105.9192,
          -7.7502
        ],
        [
          -105.5819,
          -28.3269
        ],
        [
          -76.2102,
          -75.9675
        ],
        [
          -55.3661,
          -92.7061
        ],
        [
          -38.7509,
          -101.7191
        ],
        [
          0,
          -120.1279
        ],
        [
          32.2924,
          -116.2528
        ],
        [
          60.5165,
          -104.6275
        ],
        [
          99.4607,
          -81.377
        ]
      ]
    },
    "jeep-hull": {
      "name": "Thân xe và tài xế",
      "file": "models/jeep-hull.png",
      "scale": 0.4138,
      "mounts": [
        [
          -63,
          -54
        ],
        [
          -72,
          -82
        ],
        [
          -67,
          -86
        ],
        [
          -45,
          -91
        ],
        [
          -17,
          -96
        ],
        [
          58,
          -99
        ],
        [
          80,
          -92
        ],
        [
          86,
          -81
        ],
        [
          55,
          -52
        ],
        [
          28,
          -48
        ],
        [
          14,
          -46
        ],
        [
          1,
          -42
        ],
        [
          0,
          -41
        ],
        [
          2,
          -45
        ],
        [
          -4,
          -50
        ],
        [
          -36,
          -48
        ]
      ]
    },
    "jeep-crewed": {
      "name": "Thân xe, tài xế và xạ thủ",
      "file": "models/jeep-crewed.png",
      "scale": 0.4138,
      "mounts": [
        [
          -34,
          -51
        ],
        [
          -52,
          -75
        ],
        [
          -52,
          -78
        ],
        [
          -36,
          -78
        ],
        [
          -7,
          -83
        ],
        [
          45,
          -80
        ],
        [
          63,
          -73
        ],
        [
          59,
          -58
        ],
        [
          29,
          -42
        ],
        [
          11,
          -58
        ],
        [
          2,
          -62
        ],
        [
          -9,
          -63
        ],
        [
          -2,
          -62
        ],
        [
          11,
          -62
        ],
        [
          17,
          -65
        ],
        [
          -17,
          -61
        ]
      ]
    },
    "jeep-gun": {
      "name": "Súng xoay",
      "file": "models/jeep-gun.png",
      "scale": 0.4138,
      "muzzles": [
        [
          48.99,
          -56.075
        ],
        [
          39.386,
          -39.761
        ],
        [
          23.936,
          -32.138
        ],
        [
          11.07,
          -29.35
        ],
        [
          0,
          -28.641
        ],
        [
          -11.07,
          -29.35
        ],
        [
          -23.936,
          -32.138
        ],
        [
          -39.386,
          -39.761
        ],
        [
          -48.99,
          -56.075
        ],
        [
          -39.386,
          -72.389
        ],
        [
          -23.936,
          -80.011
        ],
        [
          -11.07,
          -82.799
        ],
        [
          0,
          -83.509
        ],
        [
          11.07,
          -82.799
        ],
        [
          23.936,
          -80.011
        ],
        [
          39.386,
          -72.389
        ]
      ]
    }
  },
  "rigs": {
    "tank": {
      "base": "tank-hull",
      "upper": "tank-turret"
    },
    "jeep": {
      "base": "jeep-crewed",
      "upper": "jeep-gun"
    }
  },
  "towerTypes": {
    "TRENCH_POST": "barracks",
    "MACHINE_GUN": "machine-gun",
    "MORTAR_82": "mortar",
    "ARTILLERY_105": "artillery",
    "RADAR": "radar"
  },
  "enemyTypes": {
    "NORMAL": "infantry",
    "SCOUT": "scout",
    "ELITE": "elite",
    "TANK": "tank",
    "JEEP": "jeep",
    "AIRCRAFT": "aircraft"
  },
  "friendlySoldier": "defender",
  "effects": {
    "jeep": {
      "round": {
        "file": "effects/round-jeep.png",
        "nose": [
          157,
          48
        ]
      },
      "impact": {
        "file": "effects/impact-jeep.png",
        "frames": 18,
        "columns": 6,
        "cell": 192,
        "anchor": [
          96,
          96
        ]
      }
    },
    "tank": {
      "round": {
        "file": "effects/round-tank.png",
        "nose": [
          157,
          48
        ]
      },
      "impact": {
        "file": "effects/impact-tank.png",
        "frames": 18,
        "columns": 6,
        "cell": 192,
        "anchor": [
          96,
          162
        ]
      }
    },
    "radar": {
      "round": {
        "file": "effects/round-radar.png",
        "nose": [
          157,
          48
        ]
      },
      "impact": {
        "file": "effects/impact-radar.png",
        "frames": 18,
        "columns": 6,
        "cell": 192,
        "anchor": [
          96,
          97
        ]
      }
    },
    "mortar": {
      "round": {
        "file": "effects/round-mortar.png",
        "nose": [
          157,
          48
        ]
      },
      "impact": {
        "file": "effects/impact-mortar.png",
        "frames": 18,
        "columns": 6,
        "cell": 192,
        "anchor": [
          96,
          162
        ]
      }
    },
    "artillery": {
      "round": {
        "file": "effects/round-artillery.png",
        "nose": [
          157,
          48
        ]
      },
      "impact": {
        "file": "effects/impact-artillery.png",
        "frames": 18,
        "columns": 6,
        "cell": 192,
        "anchor": [
          96,
          162
        ]
      }
    }
  }
};
