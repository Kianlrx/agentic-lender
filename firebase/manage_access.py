"""Provision staff claims and broker assignments with Firebase Admin credentials."""

import argparse

import firebase_admin
from firebase_admin import auth, firestore


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--project", required=True, help="Firebase project ID")
    commands = parser.add_subparsers(dest="command", required=True)

    role = commands.add_parser("set-role")
    role.add_argument("uid", help="Verified staff account's Firebase Authentication UID")
    role.add_argument("role", choices=["applicant", "broker", "underwriter"])

    assignment = commands.add_parser("assign-broker")
    assignment.add_argument("application_id")
    assignment.add_argument("broker_email")

    unassignment = commands.add_parser("unassign-broker")
    unassignment.add_argument("application_id")

    args = parser.parse_args()
    firebase_admin.initialize_app(options={"projectId": args.project})

    if args.command == "set-role":
        user = auth.get_user(args.uid)
        claims = dict(user.custom_claims or {})
        if args.role == "applicant":
            claims.pop("role", None)
        else:
            claims["role"] = args.role
        auth.set_custom_user_claims(user.uid, claims or None)
        print(f"Set role in {args.project}. Ask the account holder to sign in again.")
        return

    if "/" in args.application_id:
        parser.error("Pass a single application document ID.")

    broker_uid = firestore.DELETE_FIELD
    if args.command == "assign-broker":
        broker = auth.get_user_by_email(args.broker_email)
        if broker.disabled or (broker.custom_claims or {}).get("role") != "broker":
            parser.error("The account must be an enabled broker in this project.")
        broker_uid = broker.uid

    db = firestore.client()
    db.collection("applications").document(args.application_id).update({"brokerUid": broker_uid})
    print(f"Updated broker assignment in {args.project}.")


if __name__ == "__main__":
    main()
