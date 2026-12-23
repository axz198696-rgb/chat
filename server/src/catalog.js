export const GIFT_CATALOG = [
  { id: "rose", name: "Rose", nameAr: "وردة", icon: "🌹", cost: 10, tier: "common" },
  { id: "coffee", name: "Arabic Coffee", nameAr: "قهوة عربية", icon: "☕", cost: 25, tier: "common" },
  { id: "heart", name: "Spark Heart", nameAr: "قلب متألق", icon: "💖", cost: 50, tier: "rare" },
  { id: "mic_gold", name: "Golden Mic", nameAr: "مايك ذهبي", icon: "🎤", cost: 120, tier: "rare" },
  { id: "crown", name: "Royal Crown", nameAr: "تاج ملكي", icon: "👑", cost: 300, tier: "epic" },
  { id: "rocket", name: "Star Rocket", nameAr: "صاروخ النجوم", icon: "🚀", cost: 500, tier: "legendary" },
];

export const ROOM_CATEGORIES = [
  { id: "general", label: "General", labelAr: "عام" },
  { id: "voice", label: "Voice Rooms", labelAr: "صوتيات" },
  { id: "gaming", label: "Gaming", labelAr: "ألعاب" },
  { id: "music", label: "Music", labelAr: "موسيقى" },
  { id: "tech", label: "Tech", labelAr: "تقنية" },
];

export function findGift(giftId) {
  return GIFT_CATALOG.find((g) => g.id === giftId) ?? null;
}
