package com.qclient.client.module;

public enum Category {
   COMBAT("Combat", "⚔"),
   DONUT("Donut", "✧"),
   MOVEMENT("Movement", "➤"),
   PLAYER("Player", "☻"),
   RENDER("Render", "◎"),
   QCLIENT("QClient", "모");

   private final String displayName;
   private final String icon;

   private Category(String displayName, String icon) {
      this.displayName = displayName;
      this.icon = icon;
   }

   public String getDisplayName() {
      return this.displayName;
   }

   public String getIcon() {
      return this.icon;
   }

   // $FF: synthetic method
   private static Category[] $values() {
      return new Category[]{COMBAT, DONUT, PLAYER, RENDER, QCLIENT};
   }
}
