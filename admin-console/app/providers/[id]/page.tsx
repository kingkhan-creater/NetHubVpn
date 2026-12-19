import { ProviderDetailsPage } from "@/components/screens/ProviderDetailsPage";
export default async function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  return <ProviderDetailsPage providerId={id} />;
}
