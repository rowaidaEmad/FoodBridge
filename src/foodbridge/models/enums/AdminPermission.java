package foodbridge.models.enums;


public enum AdminPermission {
    MANAGE_EVENTS,
    MANAGE_USERS,
    MANAGE_LOOKUPS,
    MANAGE_DONATIONS,
    MANAGE_BENEFICIARIES,
    MANAGE_VOLUNTEERS,
    VIEW_REPORTS,
    SEND_BROADCASTS,
    MANAGE_PERMISSIONS;

    public String key() {
        return name();
    }
}
