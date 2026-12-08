package piotr_gorczynski.soccer2;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

public final class InvitationNotificationRoute {
    public static Intent create(Context context, String invitationId, String fromNickname) {
        Uri identity = new Uri.Builder().scheme("soccer-invitation").authority(context.getPackageName())
                .appendPath("invitation").appendPath(invitationId).build();
        Intent destination = new Intent(context, InvitationsActivity.class)
                .setData(identity).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("inviteId", invitationId).putExtra("fromNickname", fromNickname)
                .putExtra("invitationSource", "notification");
        // Extras do not participate in PendingIntent identity. Data does, even
        // if two IDs have the same Java hash and therefore the same request code.
        return TermsEntryActivity.wrap(context, destination).setData(identity);
    }
}
