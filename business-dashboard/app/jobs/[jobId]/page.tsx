import { JobDetailsPage } from "@/components/screens/JobDetailsPage";
export default async function Page({ params }: { params: Promise<{ jobId: string }> }) {
  const { jobId } = await params;
  return <JobDetailsPage jobId={jobId} />;
}
