const admin = require("firebase-admin");

async function main() {
  const serviceAccount = require(process.env.GOOGLE_APPLICATION_CREDENTIALS);

  if (serviceAccount.project_id !== "crazy-coins-8a7e5") {
    throw new Error("Firebase project ID mismatch");
  }

  admin.initializeApp({
    credential: admin.credential.cert(serviceAccount)
  });

  const auth = admin.auth();
  let pageToken;
  let updated = 0;

  do {
    const page = await auth.listUsers(1000, pageToken);

    for (const user of page.users) {
      const claims = user.customClaims || {};

      if (claims.role !== "authenticated") {
        await auth.setCustomUserClaims(user.uid, {
          ...claims,
          role: "authenticated"
        });
        updated++;
      }
    }

    pageToken = page.pageToken;
  } while (pageToken);

  console.log("Users updated:", updated);
  console.log("Firebase role setup completed.");
}

main().catch(error => {
  console.error("Setup failed:", error.message);
  process.exit(1);
});
