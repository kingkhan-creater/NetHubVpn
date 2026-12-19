import { BusinessDetailsPage } from "@/components/screens/BusinessDetailsPage";
export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  return <BusinessDetailsPage businessId={id} />;
}
