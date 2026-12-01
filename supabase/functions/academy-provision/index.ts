import { createClient } from "npm:@supabase/supabase-js@2.98.0";
const response = (status: number, message: string) => new Response(JSON.stringify({message}), {status, headers:{"Content-Type":"application/json", "Cache-Control":"no-store"}});
const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
Deno.serve(async (req) => {
 if(req.method!=="POST") return response(405,"Method not allowed");
 try {
  const token = req.headers.get("Authorization")?.match(/^Bearer ([^\s]+)$/i)?.[1];
  if(!token) return response(401,"Sign in required");
  const url = Deno.env.get("SUPABASE_URL");
  const secret = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if(!url || !secret) return response(503,"Server configuration required");
  const client = createClient(url,secret,{auth:{persistSession:false,autoRefreshToken:false}});
  const {data: identity,error: authError} = await client.auth.getUser(token);
  if(authError || !identity.user) return response(401,"Invalid session");
  const actor = identity.user.id;
  const {data: profile,error: profileError} = await client.from("profiles").select("role,active").eq("id",actor).maybeSingle();
  if(profileError || profile?.role!=="admin" || profile.active!==true) return response(403,"Active administrator required");
  const body = await req.json();
  const email = typeof body.email==="string" ? body.email.trim().toLowerCase() : "";
  const role = body.role;
  const record = body.record_id;
  if(email.length>254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) || !["student","teacher","guardian"].includes(role) || typeof record!=="string" || !uuid.test(record)) return response(400,"Invalid account details");
  const table = role==="student"?"admissions":role==="teacher"?"teachers":"guardians";
  const column = role==="student"?"admission_id":role==="teacher"?"teacher_id":"guardian_id";
  const {data: directory,error: directoryError} = await client.from(table).select("id").eq("id",record).eq("active",true).maybeSingle();
  const {data: link,error: linkError} = await client.from("attendance_accounts").select("profile_id").eq(column,record).maybeSingle();
  if(directoryError || linkError || !directory || link) return response(409,"Record unavailable or already linked");
  // Recheck caller immediately before the privileged Auth operation.
  const {data: current,error: currentError} = await client.from("profiles").select("role,active").eq("id",actor).maybeSingle();
  if(currentError || current?.role!=="admin" || current.active!==true) return response(403,"Active administrator required");
  const {data: invited,error: inviteError} = await client.auth.admin.inviteUserByEmail(email);
  if(inviteError || !invited.user) return response(409,"Invitation failed; check existing account or mail configuration");
  const {error: commitError} = await client.rpc("commit_invited_account",{p_actor:actor,p_user:invited.user.id,p_role:role,p_record:record});
  // Never delete an Auth identity automatically on an ambiguous database/network failure.
  // An unlinked identity cannot sign into the academy; owner must reconcile it.
  if(commitError) return response(409,"Invitation sent but linking failed. Owner must reconcile Auth user before retrying.");
  return response(200,"Invitation sent and account linked");
 } catch { return response(500,"Request failed. Check server and account status before retrying."); }
});
