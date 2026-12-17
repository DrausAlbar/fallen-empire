package com.microgames.fallenempire.broadcast;

/** Tipo de mensaje de la línea de emisiones: cambia el icono y el color. */
public enum BroadcastKind {
    TIP("Consejo", "fa-lightbulb"),
    NEWS("Noticia", "fa-newspaper"),
    ALERT("Aviso", "fa-triangle-exclamation");

    private final String label;
    private final String icon;

    BroadcastKind(String label, String icon) {
        this.label = label;
        this.icon = icon;
    }

    public String getLabel() { return label; }
    public String getIcon() { return icon; }
}
