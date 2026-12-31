import type { ReactElement } from "react";
import type { CategoryIconName } from "../api";
import {
  BagIcon,
  BoltIcon,
  BookIcon,
  BriefcaseIcon,
  CarIcon,
  CoinsIcon,
  CutleryIcon,
  DotsIcon,
  GiftIcon,
  HeartIcon,
  HomeIcon,
  PawIcon,
  PhoneIcon,
  PlaneIcon,
  PlayIcon,
  TagIcon,
} from "../ui/icons";

export const categoryIcons: Record<CategoryIconName, { label: string; icon: ReactElement }> = {
  WORK: { label: "Trabajo", icon: <BriefcaseIcon /> },
  HOME: { label: "Vivienda", icon: <HomeIcon /> },
  FOOD: { label: "Alimentación", icon: <CutleryIcon /> },
  TRANSPORT: { label: "Transporte", icon: <CarIcon /> },
  ENTERTAINMENT: { label: "Entretenimiento", icon: <PlayIcon /> },
  HEALTH: { label: "Salud", icon: <HeartIcon /> },
  EDUCATION: { label: "Educación", icon: <BookIcon /> },
  SHOPPING: { label: "Compras", icon: <BagIcon /> },
  SERVICES: { label: "Servicios", icon: <BoltIcon /> },
  PHONE: { label: "Teléfono", icon: <PhoneIcon /> },
  TRAVEL: { label: "Viajes", icon: <PlaneIcon /> },
  GIFT: { label: "Regalos", icon: <GiftIcon /> },
  PET: { label: "Mascotas", icon: <PawIcon /> },
  SAVINGS: { label: "Ahorro", icon: <CoinsIcon /> },
  TAG: { label: "Etiqueta", icon: <TagIcon /> },
  OTHER: { label: "Otros", icon: <DotsIcon /> },
};
