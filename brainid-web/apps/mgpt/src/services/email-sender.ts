import { EmailSendersApi, type EmailSender } from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const emailSendersApi = new EmailSendersApi(undefined, '', authClient.http);

export async function fetchEmailSender(): Promise<EmailSender> {
  return unwrap((await emailSendersApi.getConfigEmailsendersGet({ currentUser: {} })).data);
}

export async function updateEmailSender(sender: EmailSender): Promise<void> {
  unwrap(
    (
      await emailSendersApi.putConfigEmailsendersUpdate({
        currentUser: {},
        emailSender: sender
      })
    ).data
  );
}
