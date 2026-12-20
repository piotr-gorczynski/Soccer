'use strict';

const { randomUUID } = require('node:crypto');
const movePath = /^(?:tournaments\/[^/]+\/)?matches\/[^/]+\/moves\/[^/]+$/;
const notificationSourcePath = /^(?:invitations\/[^/]+|supportTickets\/[^/]+(?:\/messages\/[^/]+)?)$/;

function documentDataForCopy(source, target) {
  const data = source.data();
  if (movePath.test(target.path)) return { ...data, copiedByEnvironmentSync: true };
  // A fresh marker distinguishes every overlay from a normal ticket update.
  if (notificationSourcePath.test(target.path)) return { ...data, copiedByEnvironmentSync: randomUUID() };
  return data;
}

module.exports = { documentDataForCopy };
